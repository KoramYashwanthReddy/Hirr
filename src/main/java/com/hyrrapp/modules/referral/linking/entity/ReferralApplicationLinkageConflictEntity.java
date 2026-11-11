package com.hyrrapp.modules.referral.linking.entity;

import com.hyrrapp.modules.referral.linking.model.LinkageConflictStatus;
import com.hyrrapp.modules.referral.linking.model.LinkageConflictType;
import com.hyrrapp.modules.referral.linking.model.LinkageResolutionDecision;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_application_linkage_conflicts",
        indexes = {
                @Index(name = "idx_ralc_app", columnList = "job_application_id"),
                @Index(name = "idx_ralc_company", columnList = "company_id"),
                @Index(name = "idx_ralc_status", columnList = "conflict_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralApplicationLinkageConflictEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conflict_reference", nullable = false, unique = true, length = 64)
    private String conflictReference;

    @Column(name = "job_application_id", nullable = false)
    private Long jobApplicationId;

    @Column(name = "existing_linkage_id")
    private Long existingLinkageId;

    @Column(name = "competing_referral_submission_id", nullable = false)
    private Long competingReferralSubmissionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "conflict_type", nullable = false, length = 64)
    private LinkageConflictType conflictType;

    @Enumerated(EnumType.STRING)
    @Column(name = "conflict_status", nullable = false, length = 32)
    @Builder.Default
    private LinkageConflictStatus conflictStatus = LinkageConflictStatus.PENDING_REVIEW;

    @Column(name = "conflict_details", columnDefinition = "TEXT")
    private String conflictDetails;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_decision", length = 64)
    private LinkageResolutionDecision resolutionDecision;

    @Column(name = "resolution_reason", columnDefinition = "TEXT")
    private String resolutionReason;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

