package lk.railways.booking.dto;

import lk.railways.booking.domain.TrainRun;

import java.time.LocalDate;

public record TrainRunDto(
        Long id,
        Long journeyId,
        LocalDate runDate
) {
    public static TrainRunDto from(TrainRun t) {
        return new TrainRunDto(t.getId(), t.getJourney().getId(), t.getRunDate());
    }
}
