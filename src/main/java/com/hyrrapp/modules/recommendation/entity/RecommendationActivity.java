package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Append-only durable record of recommendation interactions, clicks, and downstream business events.
 * Distinguishes between recommendation exposure (impressions) and actual user engagement.
 * Forms the core signal foundation for interest profiling and behavioral intent modeling.
 */
@Entity
@Table(
        name = "recommendation_activities",
        indexes = {
                @Index(name = "idx_rec_act_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_rec_act_user_cat_type", columnList = "user_id, category, activity_type"),
                @Index(name = "idx_rec_act_user_target", columnList = "user_id, category, target_id"),
                @Index(name = "idx_rec_act_tracking", columnList = "tracking_id"),
                @Index(name = "idx_rec_act_idempotency", columnList = "user_id, idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 60)
    private RecommendationActivityType activityType;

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

    @Column(name = "source_placement", length = 100)
    private String sourcePlacement;

    @Column(name = "metadata", length = 1000)
    private String metadata;

    @Column(name = "idempotency_key", length = 150)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
