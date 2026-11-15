package com.hyrrapp.common.incident.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_incident_evidence")
public class IncidentEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false, unique = true, length = 64)
    private String evidenceId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "evidence_type", nullable = false, length = 64)
    private String evidenceType;

    @Column(name = "source", nullable = false, length = 128)
    private String source;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "sha256_digest", nullable = false, length = 64)
    private String sha256Digest;

    @Column(name = "storage_reference", nullable = false, length = 512)
    private String storageReference;

    @Column(name = "sensitivity_classification", nullable = false, length = 32)
    @Builder.Default
    private String sensitivityClassification = "RESTRICTED";

    @Column(name = "integrity_status", nullable = false, length = 32)
    @Builder.Default
    private String integrityStatus = "VERIFIED";

    @Column(name = "collected_by", nullable = false, length = 128)
    private String collectedBy;

    @Column(name = "collected_at", nullable = false)
    @Builder.Default
    private Instant collectedAt = Instant.now();
}

