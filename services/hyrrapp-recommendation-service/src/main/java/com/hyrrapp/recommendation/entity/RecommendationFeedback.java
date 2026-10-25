package com.hyrrapp.recommendation.entity;

import com.hyrrapp.recommendation.enums.FeedbackType;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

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
                @Index(name = "idx_rec_feedback_user_cat_active", columnList = "user_id, category, is_active")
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

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.feedbackType == FeedbackType.DISMISSED && this.dismissedAt == null) {
            this.dismissedAt = now;
        }
    }
}
