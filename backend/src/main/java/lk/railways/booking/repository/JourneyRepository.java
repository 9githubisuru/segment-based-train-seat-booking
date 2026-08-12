package lk.railways.booking.repository;

import lk.railways.booking.domain.Journey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneyRepository extends JpaRepository<Journey, Long> {
}
