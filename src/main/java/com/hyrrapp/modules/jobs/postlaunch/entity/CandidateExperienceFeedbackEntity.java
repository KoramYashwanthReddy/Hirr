package com.hyrrapp.modules.jobs.postlaunch.entity;

import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Candidate experience feedback record for Trusted Job Search (Module 50).
 */
@Entity
@Table(
        name = "candidate_experience_feedbacks",
        indexes = {
                @Index(name = "idx_cef_user_id", columnList = "user_id"),
                @Index(name = "idx_cef_category", columnList = "category"),
                @Index(name = "idx_cef_review_status", columnList = "review_status"),
                @Index(name = "idx_cef_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateExperienceFeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private FeedbackCategory category;

    @Column(name = "rating", nullable = false)
    private Integer rating;

    @Column(name = "workflow_stage", nullable = false, length = 50)
    private String workflowStage;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "feedback_text", length = 1000)
    private String feedbackText;

    @Column(name = "issue_ref", length = 100)
    private String issueRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 30)
    @Builder.Default
    private FeedbackReviewStatus reviewStatus = FeedbackReviewStatus.NEW;

    @Column(name = "review_notes", length = 1000)
    private String reviewNotes;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.reviewStatus == null) this.reviewStatus = FeedbackReviewStatus.NEW;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

