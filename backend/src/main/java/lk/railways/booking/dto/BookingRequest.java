package lk.railways.booking.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record BookingRequest(
        @NotNull Long seatId,
        @NotNull Long originStationId,
        @NotNull Long destStationId,
        @NotBlank String passengerName,
        @Email String passengerEmail
) {
}
