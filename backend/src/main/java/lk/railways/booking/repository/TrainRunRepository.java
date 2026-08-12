package lk.railways.booking.repository;

import lk.railways.booking.domain.TrainRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface TrainRunRepository extends JpaRepository<TrainRun, Long> {
    Optional<TrainRun> findByJourneyIdAndRunDate(Long journeyId, LocalDate runDate);

    /**
     * The soonest run on or after the given date. Used as the "no date
     * specified" default instead of a fixed "tomorrow" offset, since a fixed
     * offset drifts out of sync with whatever dates happen to be seeded in
     * the DB as real time passes.
     */
    Optional<TrainRun> findFirstByJourneyIdAndRunDateGreaterThanEqualOrderByRunDateAsc(
            Long journeyId, LocalDate fromDate);
}
