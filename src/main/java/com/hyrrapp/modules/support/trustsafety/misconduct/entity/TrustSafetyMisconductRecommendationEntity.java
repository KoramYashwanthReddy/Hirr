package com.hyrrapp.modules.support.trustsafety.misconduct.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_misconduct_recommendations", indexes = {
        @Index(name = "idx_tsmr_rec_report_id", columnList = "report_id"),
        @Index(name = "idx_tsmr_rec_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyMisconductRecommendationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_id", nullable = false)
    private Long reportId;

    @Column(name = "report_reference", nullable = false, length = 64)
    private String reportReference;

    @Column(name = "investigation_id")
    private Long investigationId;

    @Column(name = "recommendation_type", nullable = false, length = 64)
    private String recommendationType; // REQUEST_ADDITIONAL_VERIFICATION, REFER_PROFILE_FOR_REVIEW, REFER_COMPANY_FOR_VERIFICATION, REFER_JOB_FOR_MODERATION, RECOMMEND_CONTACT_RESTRICTION, RECOMMEND_ACCOUNT_RESTRICTION, REFER_TO_TRUST_SAFETY_WORKFLOW, CLOSE_WITHOUT_ENFORCEMENT

    @Column(name = "justification", nullable = false, columnDefinition = "TEXT")
    private String justification;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, SUBMITTED, APPROVED, REJECTED, WITHDRAWN, EXECUTED

    @Column(name = "requested_by_id", nullable = false, length = 64)
    private String requestedById;

    @Column(name = "requested_by_name", nullable = false)
    private String requestedByName;

    @Column(name = "reviewed_by_id", length = 64)
    private String reviewedById;

    @Column(name = "reviewed_by_name")
    private String reviewedByName;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "executed_by_id", length = 64)
    private String executedById;

    @Column(name = "executed_by_name")
    private String executedByName;

    @Column(name = "execution_notes", columnDefinition = "TEXT")
    private String executionNotes;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

