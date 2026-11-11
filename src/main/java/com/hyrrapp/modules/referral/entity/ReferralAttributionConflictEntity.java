package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ConflictClassification;
import com.hyrrapp.modules.referral.model.ConflictResolutionDecision;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_attribution_conflicts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAttributionConflictEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "attribution_id", nullable = false)
    private Long attributionId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "candidate_user_id")
    private Long candidateUserId;

    @Column(name = "candidate_email", length = 150)
    private String candidateEmail;

    @Column(name = "existing_referrer_user_id", nullable = false)
    private Long existingReferrerUserId;

    @Column(name = "competing_referrer_user_id")
    private Long competingReferrerUserId;

    @Column(name = "competing_token_id")
    private Long competingTokenId;

    @Column(name = "competing_referral_link_id")
    private Long competingReferralLinkId;

    @Enumerated(EnumType.STRING)
    @Column(name = "conflict_classification", nullable = false, length = 48)
    private ConflictClassification conflictClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ConflictStatus status = ConflictStatus.PENDING_REVIEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_decision", length = 48)
    private ConflictResolutionDecision resolutionDecision;

    @Column(name = "resolution_reason_code", length = 64)
    private String resolutionReasonCode;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "v1.0";

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isResolved() {
        return this.status == ConflictStatus.RESOLVED
                || this.status == ConflictStatus.AUTO_RESOLVED
                || this.status == ConflictStatus.DISMISSED;
    }
}

