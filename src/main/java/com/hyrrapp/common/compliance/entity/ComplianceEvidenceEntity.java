package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity(name = "AppComplianceEvidenceEntity")
@Table(name = "app_compliance_evidence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", length = 60, nullable = false, unique = true)
    private String evidenceId;

    @Column(name = "evidence_type", length = 60, nullable = false)
    private String evidenceType; // TEST_REPORT, SBOM_METADATA, CONFIG_CHECK, AUDIT_LOG_SAMPLE, MIGRATION_RECORD, MANUAL_ASSESSMENT

    @Column(name = "control_id", length = 60, nullable = false)
    private String controlId;

    @Column(name = "source_system", length = 100, nullable = false)
    private String sourceSystem;

    @Column(name = "content_summary", columnDefinition = "TEXT", nullable = false)
    private String contentSummary;

    @Column(name = "sha256_checksum", length = 64, nullable = false)
    private String sha256Checksum;

    @Column(name = "freshness_state", length = 40, nullable = false)
    @Builder.Default
    private String freshnessState = "CURRENT"; // CURRENT, NEARING_REVIEW, EXPIRED, MISSING, INVALID, SUPERSEDED

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "collected_at", nullable = false)
    @Builder.Default
    private Instant collectedAt = Instant.now();
}

