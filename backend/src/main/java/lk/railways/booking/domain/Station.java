package lk.railways.booking.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "stations", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"journey_id", "order_index"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Station {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "journey_id", nullable = false)
    private Journey journey;

    @Column(nullable = false, length = 200)
    private String name;

    /** 0-based position of this station along the route. Drives all segment/overlap math. */
    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;

    /** Cumulative distance from the journey's first station, used for distance-based fares. */
    @Column(name = "distance_km", nullable = false, precision = 7, scale = 2)
    private BigDecimal distanceKm;
}
