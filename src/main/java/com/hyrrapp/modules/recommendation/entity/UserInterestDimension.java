package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Normalized persistence of an individual scored interest dimension for a user profile.
 */
@Entity
@Table(
        name = "user_interest_dimensions",
        indexes = {
                @Index(name = "idx_user_int_dim_profile", columnList = "profile_id"),
                @Index(name = "idx_user_int_dim_lookup", columnList = "profile_id, dimension"),
                @Index(name = "idx_user_int_dim_key", columnList = "profile_id, dimension, dimension_key", unique = true)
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserInterestProfile profile;

    @Enumerated(EnumType.STRING)
    @Column(name = "dimension", nullable = false, length = 50)
    private InterestDimension dimension;

    @Column(name = "dimension_key", nullable = false, length = 100)
    private String dimensionKey;

    @Column(name = "score", nullable = false)
    private Integer score;

    @Column(name = "evidence_count", nullable = false)
    @Builder.Default
    private Integer evidenceCount = 1;

    @Column(name = "last_interaction_at")
    private LocalDateTime lastInteractionAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.evidenceCount == null) {
            this.evidenceCount = 1;
        }
        if (this.score == null) {
            this.score = 0;
        }
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
