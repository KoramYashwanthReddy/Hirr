package com.hyrrapp.common.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_privacy_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", length = 60, nullable = false, unique = true)
    private String requestId;

    @Column(name = "request_type", length = 40, nullable = false)
    private String requestType; // ACCESS, EXPORT, CORRECTION, DELETION, ANONYMIZATION, RESTRICTION, REQUEST_STATUS

    @Column(name = "subject_identifier", length = 150, nullable = false)
    private String subjectIdentifier;

    @Column(name = "requester_email", length = 150, nullable = false)
    private String requesterEmail;

    @Column(name = "company_scope", length = 100, nullable = false)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "category_code", length = 60)
    private String categoryCode;

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "PENDING"; // PENDING, VERIFIED, IN_PROGRESS, COMPLETED, REJECTED, BLOCKED_BY_HOLD

    @Column(name = "is_verified", nullable = false)
    @Builder.Default
    private Boolean isVerified = true;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "processed_by", length = 100)
    private String processedBy;

    @Column(name = "requested_at", nullable = false)
    @Builder.Default
    private Instant requestedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;
}

