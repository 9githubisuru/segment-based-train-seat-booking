package lk.railways.booking.dto;

import lk.railways.booking.domain.Journey;

import java.time.Instant;

public record JourneyDto(
        Long id,
        String name,
        Instant createdAt
) {
    public static JourneyDto from(Journey j) {
        return new JourneyDto(j.getId(), j.getName(), j.getCreatedAt());
    }
}
