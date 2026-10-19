package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent historical record of generated recommendations.
 * Enables auditability, reproducibility, conversion analytics, and historical inspectability.
 */
@Entity
@Table(
        name = "recommendation_history",
        indexes = {
                @Index(name = "idx_rec_hist_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_rec_hist_user_cat", columnList = "user_id, category, created_at"),
                @Index(name = "idx_rec_hist_tracking", columnList = "tracking_id"),
                @Index(name = "idx_rec_hist_expires_at", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationHistory {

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

    @Column(name = "match_score", nullable = false)
    private Double matchScore;

    @Column(name = "algorithm_version", nullable = false, length = 50)
    @Builder.Default
    private String algorithmVersion = "v1.0-hybrid";

    @Column(name = "tracking_id", length = 100)
    private String trackingId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.expiresAt == null) {
            // Default 90 days retention if unspecified
            this.expiresAt = now.plusDays(90);
        }
        if (this.algorithmVersion == null) {
            this.algorithmVersion = "v1.0-hybrid";
        }
    }
}
