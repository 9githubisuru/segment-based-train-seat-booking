package lk.railways.booking.dto;

import java.math.BigDecimal;
import java.util.List;

public record AvailabilityResponse(
        Long trainRunId,
        StationDto origin,
        StationDto destination,
        BigDecimal distanceKm,
        List<SeatAvailabilityDto> seats
) {
}
