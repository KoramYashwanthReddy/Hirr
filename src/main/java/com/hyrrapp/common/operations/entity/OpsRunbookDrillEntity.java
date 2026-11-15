package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_runbook_drills")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRunbookDrillEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drill_id", nullable = false, unique = true, length = 64)
    private String drillId;

    @Column(name = "runbook_id", nullable = false, length = 64)
    private String runbookId;

    @Column(name = "drill_type", nullable = false, length = 64)
    private String drillType; // DOCUMENTATION_REVIEW, STATIC_PROCEDURE_REVIEW, AUTOMATED_TEST, CONTROLLED_SIMULATION, NON_PROD_DRILL

    @Column(name = "environment", nullable = false, length = 32)
    private String environment; // STAGING, TEST, DR_SANDBOX

    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome; // SUCCESS, PARTIAL_SUCCESS, FAILED

    @Column(name = "executed_by", nullable = false, length = 255)
    private String executedBy;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(name = "findings", columnDefinition = "TEXT")
    private String findings;

    @Column(name = "evidence_hash", length = 64)
    private String evidenceHash;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    @PrePersist
    public void prePersist() {
        if (executedAt == null) executedAt = Instant.now();
        if (durationMinutes == null) durationMinutes = 30;
        if (environment == null) environment = "STAGING";
        if (outcome == null) outcome = "SUCCESS";
    }
}

