package com.hyrrapp.modules.support.trustsafety.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_protective_recommendations", indexes = {
        @Index(name = "idx_tspr_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tspr_status", columnList = "status"),
        @Index(name = "idx_tspr_recommendation_type", columnList = "recommendation_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProtectiveActionRecommendationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "recommendation_type", nullable = false, length = 64)
    private String recommendationType; // REQUEST_COMPANY_VERIFICATION, REQUEST_ADDITIONAL_INFO, REFER_MODERATION_REVIEW, RESTRICT_JOB_POSTING, REMOVE_JOB_POSTING, REVIEW_COMPANY_PROFILE, FURTHER_INVESTIGATION, CLOSE_WITHOUT_ACTION

    @Column(name = "target_entity_type", nullable = false, length = 64)
    private String targetEntityType; // JOB_POSTING, COMPANY, RECRUITER

    @Column(name = "target_entity_id", nullable = false, length = 128)
    private String targetEntityId;

    @Column(name = "target_entity_name", length = 255)
    private String targetEntityName;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, SUBMITTED_FOR_REVIEW, APPROVED, REJECTED, WITHDRAWN, EXECUTED

    @Column(name = "requested_by_id", nullable = false, length = 64)
    private String requestedById;

    @Column(name = "requested_by_name", nullable = false, length = 255)
    private String requestedByName;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "reviewed_by_id", length = 64)
    private String reviewedById;

    @Column(name = "reviewed_by_name", length = 255)
    private String reviewedByName;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_decision_notes", columnDefinition = "TEXT")
    private String reviewDecisionNotes;

    @Column(name = "execution_actor_id", length = 64)
    private String executionActorId;

    @Column(name = "execution_timestamp")
    private LocalDateTime executionTimestamp;

    @Column(name = "execution_reference", length = 128)
    private String executionReference;

    @Column(name = "execution_outcome", columnDefinition = "TEXT")
    private String executionOutcome;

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
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

