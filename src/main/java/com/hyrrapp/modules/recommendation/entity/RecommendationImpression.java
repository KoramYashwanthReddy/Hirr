package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Append-only persistent record of recommendation delivery and impression events.
 * Used for conversion analysis, CTR calculation, and freshness ranking.
 */
@Entity
@Table(
        name = "recommendation_impressions",
        indexes = {
                @Index(name = "idx_rec_impressions_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_rec_impressions_user_cat_target", columnList = "user_id, category, target_id"),
                @Index(name = "idx_rec_impressions_tracking", columnList = "tracking_id"),
                @Index(name = "idx_rec_impressions_idempotency", columnList = "user_id, idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationImpression {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private RecommendationCategory category;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "tracking_id", length = 100)
    private String trackingId;

    @Column(name = "position")
    private Integer position;

    @Column(name = "dwell_time_ms")
    private Long dwellTimeMs;

    @Column(name = "idempotency_key", length = 150)
    private String idempotencyKey;

    @Column(name = "source_placement", length = 100)
    private String sourcePlacement;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
