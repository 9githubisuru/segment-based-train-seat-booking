package lk.railways.booking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "fare")
public record FareProperties(
        BigDecimal reservedRatePerKm,
        BigDecimal minimumFare
) {
}
