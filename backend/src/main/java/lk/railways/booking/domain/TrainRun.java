package lk.railways.booking.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * One physical departure of a Journey on a given date. Seat availability is
 * scoped to a TrainRun so the same seat becomes freely bookable again on a
 * different day, without needing to touch or archive past bookings.
 */
@Entity
@Table(name = "train_runs", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"journey_id", "run_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrainRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "journey_id", nullable = false)
    private Journey journey;

    @Column(name = "run_date", nullable = false)
    private LocalDate runDate;
}
