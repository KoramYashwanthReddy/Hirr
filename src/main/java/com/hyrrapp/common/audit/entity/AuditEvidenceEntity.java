package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_evidence_registry")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false, unique = true, length = 64)
    private String evidenceId;

    @Column(name = "evidence_type", nullable = false, length = 64)
    private String evidenceType; // AUDIT_EXTRACT, CONFIG_SNAPSHOT, INVESTIGATION_RECORD, TEST_RESULTS, COMPLIANCE_REPORT_ARTIFACT, INTEGRITY_VERIFICATION

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "originating_system", nullable = false, length = 100)
    private String originatingSystem;

    @Column(name = "creator_email", nullable = false, length = 255)
    private String creatorEmail;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "evidence_format", nullable = false, length = 32)
    private String evidenceFormat; // JSON, CSV, PDF, TXT

    @Column(name = "content_payload", columnDefinition = "TEXT")
    private String contentPayload;

    @Column(name = "lifecycle_status", nullable = false, length = 40)
    private String lifecycleStatus; // CREATED, VERIFIED, UNDER_REVIEW, APPROVED, EXPIRED, SUBJECT_TO_LEGAL_HOLD, RETENTION_ELIGIBLE, DELETION_PENDING, DELETED

    @Column(name = "retention_policy_id", length = 64)
    private String retentionPolicyId;

    @Column(name = "has_legal_hold", nullable = false)
    private boolean hasLegalHold;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus; // PENDING, VALID, TAMPERED

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
        if (evidenceFormat == null) {
            evidenceFormat = "JSON";
        }
        if (lifecycleStatus == null) {
            lifecycleStatus = "CREATED";
        }
        if (verificationStatus == null) {
            verificationStatus = "PENDING";
        }
        if (companyScope == null) {
            companyScope = "GLOBAL";
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

