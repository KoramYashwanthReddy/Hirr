package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

@Entity
@Table(name = "iam_compliance_evidence")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceEvidenceEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "evidence_code", nullable = false, unique = true, length = 64) private String evidenceCode;
    @Column(name = "control_id", nullable = false) private Long controlId;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "collection_mode", nullable = false, length = 24) private CollectionMode collectionMode;
    @Enumerated(EnumType.STRING) @Column(name = "source_module", nullable = false, length = 32) private SourceModule sourceModule;
    @Column(name = "provenance_ref", nullable = false, length = 180) private String provenanceRef;
    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT") private String payloadJson;
    @Column(name = "sha256_digest", nullable = false, length = 64) private String sha256Digest;
    @Enumerated(EnumType.STRING) @Column(name = "evidence_status", nullable = false, length = 24) private EvidenceStatus evidenceStatus;
    @Column(name = "submitted_by") private Long submittedBy;
    @Column(name = "validated_by") private Long validatedBy;
    @Column(name = "validated_at") private Instant validatedAt;
    @Column(name = "collected_at", nullable = false) private Instant collectedAt;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "legal_hold", nullable = false) @Builder.Default private boolean legalHold = false;
    @Column(name = "legal_hold_reason", length = 300) private String legalHoldReason;
    @Column(name = "retention_until") private Instant retentionUntil;
    @Column(name = "masked_fields_note", length = 200) private String maskedFieldsNote;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (collectedAt == null) collectedAt = now; }
}
