package com.hyrrapp.common.continuity.entity;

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
@Table(name = "app_continuity_drills")
public class ContinuityDrillEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drill_id", nullable = false, unique = true, length = 64)
    private String drillId;

    @Column(name = "scenario_code", nullable = false, length = 64)
    private String scenarioCode;

    @Column(name = "runbook_id", nullable = false, length = 64)
    private String runbookId;

    @Column(name = "target_environment", nullable = false, length = 64)
    @Builder.Default
    private String targetEnvironment = "ISOLATED_SANDBOX";

    @Column(name = "backup_reference", nullable = false, length = 128)
    private String backupReference;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "COMPLETED"; // IN_PROGRESS, COMPLETED, FAILED

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private Instant startedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_seconds", nullable = false)
    @Builder.Default
    private Integer durationSeconds = 0;

    @Column(name = "rto_achieved_seconds")
    private Integer rtoAchievedSeconds;

    @Column(name = "rpo_achieved_seconds")
    private Integer rpoAchievedSeconds;

    @Column(name = "rto_met", nullable = false)
    @Builder.Default
    private Boolean rtoMet = true;

    @Column(name = "rpo_met", nullable = false)
    @Builder.Default
    private Boolean rpoMet = true;

    @Column(name = "schema_verified", nullable = false)
    @Builder.Default
    private Boolean schemaVerified = true;

    @Column(name = "integrity_verified", nullable = false)
    @Builder.Default
    private Boolean integrityVerified = true;

    @Column(name = "operator", nullable = false, length = 128)
    private String operator;

    @Column(name = "approver", length = 128)
    private String approver;

    @Column(name = "evidence_checksum_sha256", nullable = false, length = 64)
    private String evidenceChecksumSha256;

    @Column(name = "notes", length = 1000)
    private String notes;
}
