package lk.railways.booking.controller;

import lk.railways.booking.repository.JourneyRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    private final JourneyRepository journeyRepository;

    public HealthController(JourneyRepository journeyRepository) {
        this.journeyRepository = journeyRepository;
    }

    /**
     * Confirms the app booted, connected to Postgres, and Flyway migrations +
     * seed data applied successfully - a quick way to check today's scaffold
     * before any booking logic exists yet.
     */
    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "journeysSeeded", journeyRepository.count()
        );
    }
}
