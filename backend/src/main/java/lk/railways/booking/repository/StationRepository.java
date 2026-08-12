package lk.railways.booking.repository;

import lk.railways.booking.domain.Station;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StationRepository extends JpaRepository<Station, Long> {
    List<Station> findByJourneyIdOrderByOrderIndexAsc(Long journeyId);
}
