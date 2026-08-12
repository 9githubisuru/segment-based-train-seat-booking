package lk.railways.booking.repository;

import lk.railways.booking.domain.Seat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByCoachIdOrderBySeatNumberAsc(Long coachId);

    List<Seat> findByCoachJourneyIdAndCoachCoachType(Long journeyId, lk.railways.booking.domain.CoachType coachType);
}
