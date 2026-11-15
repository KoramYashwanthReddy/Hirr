package com.hyrrapp.modules.support.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_privacy_requests", indexes = {
    @Index(name = "idx_spr_request_id", columnList = "requestId"),
    @Index(name = "idx_spr_requester_id", columnList = "requesterId"),
    @Index(name = "idx_spr_subject_id", columnList = "subjectIdentifier"),
    @Index(name = "idx_spr_status", columnList = "status"),
    @Index(name = "idx_spr_company_scope", columnList = "companyScope"),
    @Index(name = "idx_spr_created_at", columnList = "createdAt")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPrivacyRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, unique = true, length = 64)
    private String requestId;

    @Column(name = "requester_id", nullable = false, length = 64)
    private String requesterId;

    @Column(name = "requester_email", nullable = false, length = 255)
    private String requesterEmail;

    @Column(name = "subject_identifier", nullable = false, length = 255)
    private String subjectIdentifier;

    @Column(name = "category", nullable = false, length = 64)
    private String category; // ACCESS_EXPORT, RECTIFICATION, ERASURE, RESTRICTION, OBJECTION, AUTOMATED_DECISION_OPT_OUT, THIRD_PARTY_REVOCATION, CONSENT_WITHDRAWAL

    @Column(name = "status", nullable = false, length = 64)
    private String status; // SUBMITTED, IDENTITY_VERIFICATION_REQUIRED, VERIFIED, UNDER_REVIEW, APPROVED, REJECTED, PROCESSING, COMPLETED, PARTIALLY_FAILED, FAILED, CANCELLED

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "verification_token_hash", length = 128)
    private String verificationTokenHash;

    @Column(name = "is_identity_verified", nullable = false)
    @Builder.Default
    private Boolean isIdentityVerified = false;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "reviewer_id", length = 64)
    private String reviewerId;

    @Column(name = "approved_by", length = 64)
    private String approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "discovered_records_count", nullable = false)
    @Builder.Default
    private Integer discoveredRecordsCount = 0;

    @Column(name = "processed_records_count", nullable = false)
    @Builder.Default
    private Integer processedRecordsCount = 0;

    @Column(name = "failed_records_count", nullable = false)
    @Builder.Default
    private Integer failedRecordsCount = 0;

    @Column(name = "failure_details", columnDefinition = "TEXT")
    private String failureDetails;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;
}

