package lk.railways.booking.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One passenger's reservation of one seat for one leg (originIndex -> destIndex)
 * of one specific TrainRun.
 *
 * Correctness note: overlap-safety for concurrent bookings is NOT enforced here
 * in application code. It is enforced by the `no_overlapping_confirmed_bookings`
 * EXCLUDE constraint defined in V1__init_schema.sql, which Postgres checks
 * atomically as part of the INSERT itself. That is what makes this safe under
 * concurrent transactions - a "check availability, then insert" pattern in
 * application code alone is inherently racy, because two transactions can both
 * pass the check before either commits its write.
 */
@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_id", nullable = false)
    private Seat seat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "train_run_id", nullable = false)
    private TrainRun trainRun;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origin_station_id", nullable = false)
    private Station originStation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dest_station_id", nullable = false)
    private Station destStation;

    /** Denormalised copy of originStation.orderIndex at booking time - used by the DB exclusion constraint. */
    @Column(name = "origin_index", nullable = false)
    private Integer originIndex;

    /** Denormalised copy of destStation.orderIndex at booking time - used by the DB exclusion constraint. */
    @Column(name = "dest_index", nullable = false)
    private Integer destIndex;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private BookingStatus status = BookingStatus.CONFIRMED;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fare;

    @Column(name = "passenger_name", nullable = false, length = 200)
    private String passengerName;

    @Column(name = "passenger_email", length = 200)
    private String passengerEmail;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;
}
