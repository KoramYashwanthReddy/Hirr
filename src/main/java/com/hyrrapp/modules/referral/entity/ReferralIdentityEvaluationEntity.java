package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.IdentityEvaluationStatus;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity representing an authoritative referral identity relationship evaluation.
 * Captures self-referral checks, participant relationship classifications, and evidence links.
 */
@Entity
@Table(
        name = "referral_identity_evaluations",
        indexes = {
                @Index(name = "idx_ref_ident_eval_company", columnList = "company_id"),
                @Index(name = "idx_ref_ident_eval_referral", columnList = "referral_id"),
                @Index(name = "idx_ref_ident_eval_referrer", columnList = "referrer_user_id"),
                @Index(name = "idx_ref_ident_eval_candidate", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_ident_eval_rel_status", columnList = "company_id, primary_relationship"),
                @Index(name = "idx_ref_ident_eval_idempotency", columnList = "company_id, idempotency_key"),
                @Index(name = "idx_ref_ident_eval_timestamp", columnList = "company_id, evaluated_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralIdentityEvaluationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_reference", nullable = false, unique = true, length = 64)
    private String evaluationReference;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "referrer_user_id", nullable = false)
    private Long referrerUserId;

    @Column(name = "candidate_user_id")
    private Long candidateUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_relationship", nullable = false, length = 64)
    private IdentityRelationshipType primaryRelationship;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_status", nullable = false, length = 32)
    @Builder.Default
    private IdentityEvaluationStatus evaluationStatus = IdentityEvaluationStatus.COMPLETED;

    @Column(name = "is_self_referral", nullable = false)
    @Builder.Default
    private Boolean isSelfReferral = false;

    @Column(name = "requires_human_review", nullable = false)
    @Builder.Default
    private Boolean requiresHumanReview = false;

    @Column(name = "detection_policy_version", nullable = false, length = 64)
    @Builder.Default
    private String detectionPolicyVersion = "IDENTITY-POL-V1";

    @Column(name = "evaluation_summary", columnDefinition = "TEXT")
    private String evaluationSummary;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "evaluated_by_user_id", nullable = false)
    private Long evaluatedByUserId;

    @Column(name = "evaluated_at", nullable = false)
    @Builder.Default
    private LocalDateTime evaluatedAt = LocalDateTime.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "evaluation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReferralIdentityFindingEntity> findings = new ArrayList<>();

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (evaluatedAt == null) evaluatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

