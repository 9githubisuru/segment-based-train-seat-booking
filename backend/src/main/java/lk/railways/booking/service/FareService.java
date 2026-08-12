package lk.railways.booking.service;

import lk.railways.booking.config.FareProperties;
import lk.railways.booking.domain.Station;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fare calculation, kept separate from booking logic so pricing rules
 * (peak pricing, coach-class multipliers, promotions, etc.) can evolve
 * without touching the booking/concurrency code.
 */
@Service
public class FareService {

    private final FareProperties fareProperties;

    public FareService(FareProperties fareProperties) {
        this.fareProperties = fareProperties;
    }

    /**
     * Fare is proportional to the distance actually travelled between the two
     * stations - the core fix for the fairness problem described in the
     * brief, where today's rigid booking forces a partial-journey passenger
     * to pay as if they rode the whole route.
     */
    public BigDecimal calculateFare(Station origin, Station dest) {
        BigDecimal distance = dest.getDistanceKm().subtract(origin.getDistanceKm());
        BigDecimal fare = distance.multiply(fareProperties.reservedRatePerKm())
                .setScale(2, RoundingMode.HALF_UP);
        return fare.max(fareProperties.minimumFare());
    }
}
