package lk.railways.booking.repository;

import lk.railways.booking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /**
     * Reserved-coach seats on the given run that have NO confirmed booking
     * overlapping [originIndex, destIndex). Mirrors the overlap logic of the
     * no_overlapping_confirmed_bookings exclusion constraint in the DB, so the
     * read path and the write-time guarantee agree on what "available" means.
     *
     * This is a read used to populate the UI - it is NOT what prevents double
     * booking under concurrency (the DB constraint is). Two requests can both
     * see a seat as "available" here and race to book it; exactly one INSERT
     * will succeed and the other will fail the exclusion constraint, which the
     * service layer translates into a 409 for the loser.
     */
    @Query(value = """
        SELECT s.id
        FROM seats s
        JOIN coaches c ON c.id = s.coach_id
        WHERE c.journey_id = :journeyId
          AND c.coach_type = 'RESERVED'
          AND NOT EXISTS (
              SELECT 1 FROM bookings b
              WHERE b.seat_id = s.id
                AND b.train_run_id = :trainRunId
                AND b.status = 'CONFIRMED'
                AND int4range(b.origin_index, b.dest_index) && int4range(:originIndex, :destIndex)
          )
        ORDER BY s.id
        """, nativeQuery = true)
    List<Long> findAvailableSeatIds(@Param("journeyId") Long journeyId,
                                     @Param("trainRunId") Long trainRunId,
                                     @Param("originIndex") Integer originIndex,
                                     @Param("destIndex") Integer destIndex);

    List<Booking> findByTrainRunIdAndStatus(Long trainRunId, lk.railways.booking.domain.BookingStatus status);
}
