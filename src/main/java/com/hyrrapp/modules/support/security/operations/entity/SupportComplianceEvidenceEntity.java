package com.hyrrapp.modules.support.security.operations.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_security_compliance_evidence", indexes = {
    @Index(name = "idx_sec_evd_id", columnList = "evidence_id"),
    @Index(name = "idx_sec_evd_ctrl", columnList = "control_id"),
    @Index(name = "idx_sec_evd_cat", columnList = "category"),
    @Index(name = "idx_sec_evd_status", columnList = "verification_status"),
    @Index(name = "idx_sec_evd_company", columnList = "company_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportComplianceEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false, unique = true, length = 64)
    private String evidenceId;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    private String category; // ACCESS_CONTROL, INCIDENT_RESPONSE, AUDIT_LOGGING, CRYPTOGRAPHY_KEYS, DATA_PROTECTION, SECURITY_TRAINING, VULNERABILITY_MGMT

    @Column(name = "control_id", nullable = false, length = 64)
    private String controlId; // CTRL-AC-01, CTRL-IR-01, CTRL-SC-01, etc.

    @Column(name = "related_incident_reference", length = 64)
    private String relatedIncidentReference;

    @Column(name = "related_campaign_id", length = 64)
    private String relatedCampaignId;

    @Column(name = "source_type", nullable = false, length = 64)
    private String sourceType; // SYSTEM_GENERATED, FILE_UPLOAD, AUDIT_PLATFORM_RUN, CONFIG_AUDIT

    @Column(name = "source_record_id", length = 128)
    private String sourceRecordId;

    @Column(name = "storage_path_or_uri", length = 512)
    private String storagePathOrUri;

    @Column(name = "file_name", length = 256)
    private String fileName;

    @Column(name = "mime_type", length = 64)
    @Builder.Default
    private String mimeType = "application/json";

    @Column(name = "file_size_bytes")
    @Builder.Default
    private Long fileSizeBytes = 0L;

    @Column(name = "sha256_checksum", nullable = false, length = 64)
    private String sha256Checksum;

    @Column(name = "classification", nullable = false, length = 32)
    @Builder.Default
    private String classification = "INTERNAL"; // PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED

    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private String verificationStatus = "PENDING_REVIEW"; // PENDING_REVIEW, VERIFIED, REJECTED, EXPIRED, SUPERSEDED

    @Column(name = "verified_at")
    private OffsetDateTime verifiedAt;

    @Column(name = "verified_by", length = 128)
    private String verifiedBy;

    @Column(name = "review_rationale", columnDefinition = "TEXT")
    private String reviewRationale;

    @Column(name = "collected_by", nullable = false, length = 128)
    private String collectedBy;

    @Column(name = "collected_at", nullable = false)
    @Builder.Default
    private OffsetDateTime collectedAt = OffsetDateTime.now();

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "company_id")
    private Long companyId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}

