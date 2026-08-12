package lk.railways.booking.controller;

import lk.railways.booking.dto.JourneyDto;
import lk.railways.booking.dto.StationDto;
import lk.railways.booking.dto.TrainRunDto;
import lk.railways.booking.exception.ResourceNotFoundException;
import lk.railways.booking.repository.JourneyRepository;
import lk.railways.booking.repository.StationRepository;
import lk.railways.booking.repository.TrainRunRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class JourneyController {

    private final JourneyRepository journeyRepository;
    private final StationRepository stationRepository;
    private final TrainRunRepository trainRunRepository;

    public JourneyController(JourneyRepository journeyRepository,
                              StationRepository stationRepository,
                              TrainRunRepository trainRunRepository) {
        this.journeyRepository = journeyRepository;
        this.stationRepository = stationRepository;
        this.trainRunRepository = trainRunRepository;
    }

    @GetMapping("/journeys")
    public List<JourneyDto> listJourneys() {
        return journeyRepository.findAll().stream().map(JourneyDto::from).toList();
    }

    @GetMapping("/journeys/{journeyId}/stations")
    public List<StationDto> listStations(@PathVariable Long journeyId) {
        return stationRepository.findByJourneyIdOrderByOrderIndexAsc(journeyId)
                .stream().map(StationDto::from).toList();
    }

    /**
     * Finds a train run for a journey. If `date` is given, looks up that
     * exact date. If omitted, returns the SOONEST upcoming run instead of
     * assuming "tomorrow" - a fixed offset would drift out of sync with
     * whatever dates are actually seeded/scheduled as real time passes.
     *
     * @Transactional(readOnly = true) here ensures the Hibernate session is
     * still open while we map the entity to a DTO (TrainRun.journey is a
     * lazy association) - without it, DTO mapping would race against
     * open-in-view=false closing the session right after the repository call.
     */
    @Transactional(readOnly = true)
    @GetMapping("/journeys/{journeyId}/train-runs")
    public TrainRunDto getTrainRun(@PathVariable Long journeyId,
                                    @RequestParam(required = false) LocalDate date) {
        if (date != null) {
            return trainRunRepository.findByJourneyIdAndRunDate(journeyId, date)
                    .map(TrainRunDto::from)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "No train run for journey " + journeyId + " on " + date));
        }
        return trainRunRepository
                .findFirstByJourneyIdAndRunDateGreaterThanEqualOrderByRunDateAsc(journeyId, LocalDate.now())
                .map(TrainRunDto::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No upcoming train run scheduled for journey " + journeyId));
    }
}
