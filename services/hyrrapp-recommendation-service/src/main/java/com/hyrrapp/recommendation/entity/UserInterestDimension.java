package com.hyrrapp.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_interest_dimensions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_user_dimension", columnNames = {"user_id", "dimension"})
        },
        indexes = {
                @Index(name = "idx_user_dim_user", columnList = "user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInterestDimension {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "dimension", nullable = false, length = 50)
    private String dimension;

    @Column(name = "affinity_score", nullable = false)
    @Builder.Default
    private Double affinityScore = 0.0;

    @Column(name = "confidence", nullable = false)
    @Builder.Default
    private Integer confidence = 50;

    @Column(name = "interaction_count", nullable = false)
    @Builder.Default
    private Integer interactionCount = 0;

    @Column(name = "last_signal_at", nullable = false)
    private LocalDateTime lastSignalAt;

    @PrePersist
    @PreUpdate
    public void onSave() {
        this.lastSignalAt = LocalDateTime.now();
        if (this.affinityScore == null) this.affinityScore = 0.0;
        if (this.confidence == null) this.confidence = 50;
        if (this.interactionCount == null) this.interactionCount = 0;
    }
}
