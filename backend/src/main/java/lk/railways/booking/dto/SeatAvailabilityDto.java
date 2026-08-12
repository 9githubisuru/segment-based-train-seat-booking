package lk.railways.booking.dto;

import java.math.BigDecimal;

public record SeatAvailabilityDto(
        Long seatId,
        String seatNumber,
        String coachNumber,
        BigDecimal fare,
        boolean available
) {
}
