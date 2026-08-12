package lk.railways.booking.dto;

import lk.railways.booking.domain.Booking;

import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(
        Long bookingId,
        Long seatId,
        String seatNumber,
        String coachNumber,
        String originStationName,
        String destStationName,
        BigDecimal fare,
        String status,
        Instant createdAt
) {
    public static BookingResponse from(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getSeat().getId(),
                b.getSeat().getSeatNumber(),
                b.getSeat().getCoach().getCoachNumber(),
                b.getOriginStation().getName(),
                b.getDestStation().getName(),
                b.getFare(),
                b.getStatus().name(),
                b.getCreatedAt()
        );
    }
}
