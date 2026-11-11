package com.hyrrapp.modules.referral.privacy.entity;

import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_privacy_requests",
        indexes = {
                @Index(name = "idx_ref_priv_req_ref", columnList = "request_ref", unique = true),
                @Index(name = "idx_ref_priv_req_user", columnList = "candidate_user_id, status"),
                @Index(name = "idx_ref_priv_req_status_created", columnList = "status, created_at DESC"),
                @Index(name = "idx_ref_priv_req_idem", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralPrivacyRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_ref", nullable = false, unique = true, length = 64)
    private String requestRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 32)
    private ReferralPrivacyRequestType requestType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ReferralPrivacyRequestStatus status = ReferralPrivacyRequestStatus.PENDING;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "candidate_email", length = 150)
    private String candidateEmail;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "legal_hold_blocked", nullable = false)
    @Builder.Default
    private boolean legalHoldBlocked = false;

    @Column(name = "anonymized_records_count", nullable = false)
    @Builder.Default
    private int anonymizedRecordsCount = 0;

    @Column(name = "purged_files_count", nullable = false)
    @Builder.Default
    private int purgedFilesCount = 0;

    @Column(name = "idempotency_key", length = 128, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

