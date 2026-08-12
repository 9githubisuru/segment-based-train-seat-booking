package lk.railways.booking.repository;

import lk.railways.booking.domain.Coach;
import lk.railways.booking.domain.CoachType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoachRepository extends JpaRepository<Coach, Long> {
    List<Coach> findByJourneyIdAndCoachTypeOrderByDisplayOrderAsc(Long journeyId, CoachType coachType);
}
