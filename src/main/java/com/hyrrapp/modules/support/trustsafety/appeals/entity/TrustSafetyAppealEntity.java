package com.hyrrapp.modules.support.trustsafety.appeals.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_appeals", indexes = {
        @Index(name = "idx_tsa_appeal_reference", columnList = "appeal_reference"),
        @Index(name = "idx_tsa_enforcement_id", columnList = "enforcement_action_id"),
        @Index(name = "idx_tsa_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsa_appellant_user_id", columnList = "appellant_user_id"),
        @Index(name = "idx_tsa_status", columnList = "status"),
        @Index(name = "idx_tsa_assigned_reviewer", columnList = "assigned_reviewer_id"),
        @Index(name = "idx_tsa_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyAppealEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appeal_reference", nullable = false, unique = true, length = 64)
    private String appealReference;

    @Column(name = "enforcement_action_id", nullable = false)
    private Long enforcementActionId;

    @Column(name = "enforcement_reference", nullable = false, length = 64)
    private String enforcementReference;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "appellant_user_id", nullable = false)
    private Long appellantUserId;

    @Column(name = "appellant_email", nullable = false, length = 255)
    private String appellantEmail;

    @Column(name = "appellant_role", nullable = false, length = 64)
    private String appellantRole;

    @Column(name = "appeal_category", nullable = false, length = 64)
    private String appealCategory;

    @Column(name = "appeal_reason", nullable = false, columnDefinition = "TEXT")
    private String appealReason;

    @Column(name = "supporting_context", columnDefinition = "TEXT")
    private String supportingContext;

    @Column(name = "supporting_evidence_references", length = 1024)
    private String supportingEvidenceReferences;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "SUBMITTED";

    @Column(name = "assigned_reviewer_id", length = 64)
    private String assignedReviewerId;

    @Column(name = "assigned_reviewer_name", length = 255)
    private String assignedReviewerName;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "review_started_at")
    private LocalDateTime reviewStartedAt;

    @Column(name = "final_outcome", length = 64)
    private String finalOutcome;

    @Column(name = "outcome_rationale", columnDefinition = "TEXT")
    private String outcomeRationale;

    @Column(name = "decided_by_id", length = 64)
    private String decidedById;

    @Column(name = "decided_by_name", length = 255)
    private String decidedByName;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "follow_up_action_type", length = 64)
    @Builder.Default
    private String followUpActionType = "NONE";

    @Column(name = "follow_up_status", length = 64)
    @Builder.Default
    private String followUpStatus = "NONE";

    @Column(name = "follow_up_details", columnDefinition = "TEXT")
    private String followUpDetails;

    @Column(name = "follow_up_executed_at")
    private LocalDateTime followUpExecutedAt;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "withdrawal_reason", columnDefinition = "TEXT")
    private String withdrawalReason;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

