package lk.railways.booking.service;

import lk.railways.booking.dto.BookingRequest;
import lk.railways.booking.exception.SeatNotAvailableException;
import lk.railways.booking.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the core correctness claim of this system: when two requests try to
 * book the SAME seat for the SAME (or overlapping) leg at the same instant,
 * exactly one succeeds and the other receives a clean SeatNotAvailableException
 * (409 at the HTTP layer) - never both succeeding, never both failing.
 *
 * Runs against real Postgres via Testcontainers (not H2) because the
 * guarantee under test is the `no_overlapping_confirmed_bookings` exclusion
 * constraint itself, which only exists in Postgres.
 */
@Testcontainers
@SpringBootTest
class BookingConcurrencyTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("train_booking")
            .withUsername("booking_app")
            .withPassword("booking_app");

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    // Seed data (V2 migration) gives us journey 1, stations 0..10, train run
    // seeded for tomorrow, and reserved coach seats. We look up a concrete
    // seat/train-run id at test time rather than hardcoding, since IDs are
    // assigned by the DB sequence.
    private Long trainRunId;
    private Long seatId;
    private Long colomboFortId; // order_index 0
    private Long kandyId;       // order_index 2
    private Long badullaId;     // order_index 10

    @Autowired
    private lk.railways.booking.repository.TrainRunRepository trainRunRepository;
    @Autowired
    private lk.railways.booking.repository.StationRepository stationRepository;
    @Autowired
    private lk.railways.booking.repository.SeatRepository seatRepository;
    @Autowired
    private lk.railways.booking.repository.CoachRepository coachRepository;

    @BeforeEach
    void setUp() {
        trainRunId = trainRunRepository.findAll().get(0).getId();

        var stations = stationRepository.findByJourneyIdOrderByOrderIndexAsc(1L);
        colomboFortId = stations.stream().filter(s -> s.getOrderIndex() == 0).findFirst().orElseThrow().getId();
        kandyId = stations.stream().filter(s -> s.getOrderIndex() == 2).findFirst().orElseThrow().getId();
        badullaId = stations.stream().filter(s -> s.getOrderIndex() == 10).findFirst().orElseThrow().getId();

        var reservedCoach = coachRepository
                .findByJourneyIdAndCoachTypeOrderByDisplayOrderAsc(1L, lk.railways.booking.domain.CoachType.RESERVED)
                .get(0);
        seatId = seatRepository.findByCoachIdOrderBySeatNumberAsc(reservedCoach.getId()).get(0).getId();
    }

    @Test
    void concurrentBookingsForSameSeatAndSameLeg_exactlyOneSucceeds() throws InterruptedException {
        int attempts = 10;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        var request = new BookingRequest(seatId, colomboFortId, kandyId, "Passenger", "p@example.com");

        var futures = new java.util.ArrayList<Future<?>>();
        for (int i = 0; i < attempts; i++) {
            futures.add(pool.submit(() -> {
                try {
                    startGate.await();
                    bookingService.createBooking(trainRunId, request);
                    successes.incrementAndGet();
                } catch (SeatNotAvailableException e) {
                    conflicts.incrementAndGet();
                } catch (InterruptedException ignored) {
                }
            }));
        }

        startGate.countDown(); // release all threads at once
        for (Future<?> f : futures) {
            try {
                f.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException | TimeoutException e) {
                throw new RuntimeException(e);
            }
        }
        pool.shutdown();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(attempts - 1);
    }

    @Test
    void adjacentNonOverlappingLegs_bothSucceedOnSameSeat() {
        // Colombo Fort -> Kandy and Kandy -> Badulla on the SAME seat should
        // both succeed, since they don't overlap. This is the actual feature
        // the whole system exists for.
        var firstLeg = new BookingRequest(seatId, colomboFortId, kandyId, "Passenger A", "a@example.com");
        var secondLeg = new BookingRequest(seatId, kandyId, badullaId, "Passenger B", "b@example.com");

        var firstBooking = bookingService.createBooking(trainRunId, firstLeg);
        var secondBooking = bookingService.createBooking(trainRunId, secondLeg);

        assertThat(firstBooking.bookingId()).isNotNull();
        assertThat(secondBooking.bookingId()).isNotNull();
        assertThat(firstBooking.seatId()).isEqualTo(secondBooking.seatId());
    }
}
