package com.hyrrapp.modules.recommendation.entity;

import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent representation of recommendation interaction and feedback state.
 * Stores the user's active feedback for a given recommendation category and target.
 */
@Entity
@Table(
        name = "recommendation_feedback",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_rec_feedback_user_cat_target",
                        columnNames = {"user_id", "category", "target_id"}
                )
        },
        indexes = {
                @Index(name = "idx_rec_feedback_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_rec_feedback_target_cat", columnList = "category, target_id, feedback_type"),
                @Index(name = "idx_rec_feedback_user_type", columnList = "user_id, feedback_type"),
                @Index(name = "idx_rec_feedback_user_cat_active", columnList = "user_id, category, is_active"),
                @Index(name = "idx_rec_feedback_expires", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationFeedback {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", nullable = false, length = 50)
    private FeedbackType feedbackType;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "tracking_id", length = 100)
    private String trackingId;

    @Column(name = "company_id")
    private Long companyId;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "dismissed_at")
    private LocalDateTime dismissedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
