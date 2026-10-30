package com.hyrrapp.modules.recruitment.governance.entity;

import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestStatus;
import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Candidate Privacy Request (DSAR / GDPR / CCPA) workflow entity (Module 33).
 */
@Entity
@Table(name = "recruitment_privacy_requests", indexes = {
        @Index(name = "idx_rec_privacy_candidate", columnList = "candidate_id, status"),
        @Index(name = "idx_rec_privacy_status_time", columnList = "status, created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentPrivacyRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_ref", nullable = false, unique = true, length = 64)
    private String requestRef;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "candidate_email", nullable = false, length = 120)
    private String candidateEmail;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 32)
    private PrivacyRequestType requestType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private PrivacyRequestStatus status = PrivacyRequestStatus.PENDING;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "legal_hold_blocked", nullable = false)
    @Builder.Default
    private Boolean legalHoldBlocked = false;

    @Column(name = "export_file_url", length = 255)
    private String exportFileUrl;

    @Column(name = "export_expires_at")
    private LocalDateTime exportExpiresAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}

