package lk.railways.booking.dto;

import lk.railways.booking.domain.Station;

import java.math.BigDecimal;

public record StationDto(
        Long id,
        String name,
        Integer orderIndex,
        BigDecimal distanceKm
) {
    public static StationDto from(Station s) {
        return new StationDto(s.getId(), s.getName(), s.getOrderIndex(), s.getDistanceKm());
    }
}
