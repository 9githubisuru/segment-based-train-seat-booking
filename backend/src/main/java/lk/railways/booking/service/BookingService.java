package lk.railways.booking.service;

import jakarta.persistence.EntityManager;
import lk.railways.booking.domain.*;
import lk.railways.booking.dto.*;
import lk.railways.booking.exception.InvalidBookingRequestException;
import lk.railways.booking.exception.ResourceNotFoundException;
import lk.railways.booking.exception.SeatNotAvailableException;
import lk.railways.booking.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final SeatRepository seatRepository;
    private final StationRepository stationRepository;
    private final TrainRunRepository trainRunRepository;
    private final BookingRepository bookingRepository;
    private final FareService fareService;
    private final EntityManager entityManager;

    public BookingService(SeatRepository seatRepository,
                           StationRepository stationRepository,
                           TrainRunRepository trainRunRepository,
                           BookingRepository bookingRepository,
                           FareService fareService,
                           EntityManager entityManager) {
        this.seatRepository = seatRepository;
        this.stationRepository = stationRepository;
        this.trainRunRepository = trainRunRepository;
        this.bookingRepository = bookingRepository;
        this.fareService = fareService;
        this.entityManager = entityManager;
    }

    /**
     * Lists ALL reserved-coach seats for the journey, each flagged available
     * or not for the requested leg - this powers a real seat-map UI (booked
     * seats shown as taken, not just omitted), not just an availability list.
     * "Available" here means no confirmed booking overlaps the requested leg;
     * see BookingRepository.findAvailableSeatIds javadoc for why this read is
     * a UI convenience and not itself the concurrency guarantee.
     */
    @Transactional(readOnly = true)
    public AvailabilityResponse getAvailability(Long trainRunId, Long originStationId, Long destStationId) {
        TrainRun trainRun = trainRunRepository.findById(trainRunId)
                .orElseThrow(() -> new ResourceNotFoundException("Train run not found: " + trainRunId));

        Station origin = stationRepository.findById(originStationId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + originStationId));
        Station dest = stationRepository.findById(destStationId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + destStationId));

        validateLeg(origin, dest, trainRun.getJourney().getId());

        Long journeyId = trainRun.getJourney().getId();

        var availableSeatIds = new java.util.HashSet<>(bookingRepository.findAvailableSeatIds(
                journeyId, trainRunId, origin.getOrderIndex(), dest.getOrderIndex()));

        var fare = fareService.calculateFare(origin, dest);

        List<Seat> allReservedSeats = seatRepository.findByCoachJourneyIdAndCoachCoachType(journeyId, CoachType.RESERVED);

        List<SeatAvailabilityDto> seats = allReservedSeats.stream()
                .map(s -> new SeatAvailabilityDto(
                        s.getId(), s.getSeatNumber(), s.getCoach().getCoachNumber(),
                        fare, availableSeatIds.contains(s.getId())))
                .sorted((a, b) -> {
                    int c = a.coachNumber().compareTo(b.coachNumber());
                    if (c != 0) return c;
                    try {
                        return Integer.compare(
                                Integer.parseInt(a.seatNumber()), Integer.parseInt(b.seatNumber()));
                    } catch (NumberFormatException e) {
                        return a.seatNumber().compareTo(b.seatNumber());
                    }
                })
                .toList();

        var distance = dest.getDistanceKm().subtract(origin.getDistanceKm());

        return new AvailabilityResponse(trainRunId, StationDto.from(origin), StationDto.from(dest), distance, seats);
    }

    /**
     * Creates a booking for one seat/leg. Correctness under concurrent
     * requests for the same seat/leg is ultimately guaranteed by the
     * database's no_overlapping_confirmed_bookings exclusion constraint (see
     * V1__init_schema.sql) - Postgres will never let two overlapping
     * CONFIRMED bookings exist for the same seat, full stop.
     *
     * However, under high concurrency, multiple transactions racing to
     * INSERT against the same seat can deadlock while Postgres checks the
     * GiST index backing the exclusion constraint (SQLState 40P01) - this is
     * a documented Postgres behaviour for EXCLUDE constraints under
     * concurrent writes, and is a liveness issue, not a correctness one (the
     * deadlock detector aborts one of the two transactions, so no double
     * booking ever occurs either way). To avoid surfacing a raw deadlock to
     * the client, we take a Postgres transaction-scoped advisory lock keyed
     * on the seat id before attempting the insert. This serializes concurrent
     * attempts on the SAME seat (so they queue instead of colliding inside
     * the GiST index) while leaving attempts on DIFFERENT seats fully
     * concurrent - the lock is scoped per seat id, not global.
     */
    @Transactional
    public BookingResponse createBooking(Long trainRunId, lk.railways.booking.dto.BookingRequest request) {
        TrainRun trainRun = trainRunRepository.findById(trainRunId)
                .orElseThrow(() -> new ResourceNotFoundException("Train run not found: " + trainRunId));

        Seat seat = seatRepository.findById(request.seatId())
                .orElseThrow(() -> new ResourceNotFoundException("Seat not found: " + request.seatId()));

        if (seat.getCoach().getCoachType() != CoachType.RESERVED) {
            throw new InvalidBookingRequestException("Seat " + seat.getId() + " is not in a reserved coach");
        }
        if (!seat.getCoach().getJourney().getId().equals(trainRun.getJourney().getId())) {
            throw new InvalidBookingRequestException("Seat does not belong to this journey");
        }

        Station origin = stationRepository.findById(request.originStationId())
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + request.originStationId()));
        Station dest = stationRepository.findById(request.destStationId())
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + request.destStationId()));

        validateLeg(origin, dest, trainRun.getJourney().getId());

        var fare = fareService.calculateFare(origin, dest);

        // Serialize concurrent attempts on this seat. Held for the rest of
        // this transaction and released automatically on commit/rollback.
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(:seatId)")
                .setParameter("seatId", seat.getId())
                .getSingleResult();

        Booking booking = Booking.builder()
                .seat(seat)
                .trainRun(trainRun)
                .originStation(origin)
                .destStation(dest)
                .originIndex(origin.getOrderIndex())
                .destIndex(dest.getOrderIndex())
                .status(BookingStatus.CONFIRMED)
                .fare(fare)
                .passengerName(request.passengerName())
                .passengerEmail(request.passengerEmail())
                .build();

        try {
            // saveAndFlush forces the INSERT (and therefore the exclusion
            // constraint check) to run now, inside this try block, rather
            // than being deferred to end-of-transaction flush where the
            // exception would be harder to translate cleanly.
            Booking saved = bookingRepository.saveAndFlush(booking);
            return BookingResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            log.info("Booking rejected - seat {} leg [{},{}) overlaps an existing confirmed booking on run {}",
                    seat.getId(), origin.getOrderIndex(), dest.getOrderIndex(), trainRunId);
            throw new SeatNotAvailableException(
                    "Seat " + seat.getSeatNumber() + " (coach " + seat.getCoach().getCoachNumber() +
                            ") is no longer available for " + origin.getName() + " -> " + dest.getName());
        } catch (org.springframework.dao.CannotAcquireLockException ex) {
            // Safety net: should be rare now that the advisory lock above
            // serializes same-seat attempts, but treat any remaining deadlock
            // the same way as an availability conflict rather than a 500.
            log.warn("Deadlock while booking seat {} - treating as unavailable, client should retry", seat.getId());
            throw new SeatNotAvailableException(
                    "Seat " + seat.getSeatNumber() + " (coach " + seat.getCoach().getCoachNumber() +
                            ") could not be booked due to a conflicting request - please try again");
        }
    }

    private void validateLeg(Station origin, Station dest, Long journeyId) {
        if (!origin.getJourney().getId().equals(journeyId) || !dest.getJourney().getId().equals(journeyId)) {
            throw new InvalidBookingRequestException("Stations do not belong to this journey");
        }
        if (origin.getOrderIndex() >= dest.getOrderIndex()) {
            throw new InvalidBookingRequestException("Origin must come before destination on the route");
        }
    }
}
