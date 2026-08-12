package lk.railways.booking.exception;

/**
 * Thrown when a booking attempt loses a race to a concurrent booking on the
 * same seat/leg, or when the requested leg simply overlaps an existing
 * confirmed booking. Maps to HTTP 409 Conflict.
 */
public class SeatNotAvailableException extends RuntimeException {
    public SeatNotAvailableException(String message) {
        super(message);
    }
}
