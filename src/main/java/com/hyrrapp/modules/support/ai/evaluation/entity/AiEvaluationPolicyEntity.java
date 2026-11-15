package com.hyrrapp.modules.support.ai.evaluation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_ai_evaluation_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiEvaluationPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "policy_name", nullable = false, length = 128)
    private String policyName;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "min_acceptance_score", nullable = false)
    @Builder.Default
    private Double minAcceptanceScore = 0.80;

    @Column(name = "review_threshold_score", nullable = false)
    @Builder.Default
    private Double reviewThresholdScore = 0.60;

    @Column(name = "require_evidence_check", nullable = false)
    @Builder.Default
    private Boolean requireEvidenceCheck = true;

    @Column(name = "require_structural_check", nullable = false)
    @Builder.Default
    private Boolean requireStructuralCheck = true;

    @Column(name = "require_human_review", nullable = false)
    @Builder.Default
    private Boolean requireHumanReview = false;

    @Column(name = "fallback_strategy", nullable = false, length = 32)
    @Builder.Default
    private String fallbackStrategy = "MANUAL_WORKFLOW";

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, PENDING_APPROVAL, APPROVED, ACTIVE, RETIRED

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "approved_by", length = 64)
    private String approvedBy;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

