package com.hyrrapp.modules.support.trustsafety.evidence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_enforcement_actions", indexes = {
        @Index(name = "idx_tsea_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsea_target", columnList = "target_type, target_id"),
        @Index(name = "idx_tsea_status", columnList = "status"),
        @Index(name = "idx_tsea_action_type", columnList = "action_type"),
        @Index(name = "idx_tsea_idempotency_key", columnList = "idempotency_key")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyEnforcementActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enforcement_reference", nullable = false, unique = true, length = 64)
    private String enforcementReference;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType; // JOB_POSTING, COMPANY, USER, RECRUITER

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "target_name", length = 255)
    private String targetName;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType; // REMOVE_JOB_POSTING, RESTRICT_COMPANY_POSTING, SUSPEND_USER_MESSAGING, REQUIRE_ADDITIONAL_VERIFICATION, FLAG_ACCOUNT_FOR_MONITORING, CLOSE_WITHOUT_ACTION

    @Column(name = "policy_reason_code", nullable = false, length = 64)
    private String policyReasonCode; // RECRUITMENT_SCAM_CONFIRMED, HARASSMENT_POLICY_VIOLATION, IMPERSONATION_CONFIRMED, FRAUDULENT_LISTING, TERMS_VIOLATION

    @Column(name = "factual_rationale", nullable = false, columnDefinition = "TEXT")
    private String factualRationale;

    @Column(name = "evidence_references", length = 1024)
    private String evidenceReferences;

    @Column(name = "scope_description", columnDefinition = "TEXT")
    private String scopeDescription;

    @Column(name = "proposed_duration_days")
    @Builder.Default
    private Integer proposedDurationDays = 0;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, CANCELLED, EXECUTION_PENDING, EXECUTED, EXECUTION_FAILED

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

    @Column(name = "decision_reason", columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "executed_by_id", length = 64)
    private String executedById;

    @Column(name = "executed_by_name", length = 255)
    private String executedByName;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "execution_outcome", length = 64)
    private String executionOutcome; // SUCCESS, TARGET_NOT_FOUND, TARGET_STATE_INVALID, DOWNSTREAM_SERVICE_ERROR, RETRY_EXHAUSTED

    @Column(name = "execution_result_details", columnDefinition = "TEXT")
    private String executionResultDetails;

    @Column(name = "idempotency_key", unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "execution_attempts", nullable = false)
    @Builder.Default
    private Integer executionAttempts = 0;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (requestedAt == null) {
            requestedAt = now;
        }
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

