package lk.railways.booking.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "coaches", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"journey_id", "coach_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Coach {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "journey_id", nullable = false)
    private Journey journey;

    @Column(name = "coach_number", nullable = false, length = 10)
    private String coachNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "coach_type", nullable = false, length = 20)
    private CoachType coachType;

    @Column(name = "seat_count", nullable = false)
    private Integer seatCount;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;
}
