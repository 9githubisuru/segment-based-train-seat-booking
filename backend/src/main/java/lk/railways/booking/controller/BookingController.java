package lk.railways.booking.controller;

import jakarta.validation.Valid;
import lk.railways.booking.dto.AvailabilityResponse;
import lk.railways.booking.dto.BookingRequest;
import lk.railways.booking.dto.BookingResponse;
import lk.railways.booking.service.BookingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/train-runs/{trainRunId}")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/availability")
    public AvailabilityResponse getAvailability(@PathVariable Long trainRunId,
                                                 @RequestParam Long originStationId,
                                                 @RequestParam Long destStationId) {
        return bookingService.getAvailability(trainRunId, originStationId, destStationId);
    }

    @PostMapping("/bookings")
    public ResponseEntity<BookingResponse> createBooking(@PathVariable Long trainRunId,
                                                           @Valid @RequestBody BookingRequest request) {
        BookingResponse response = bookingService.createBooking(trainRunId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
