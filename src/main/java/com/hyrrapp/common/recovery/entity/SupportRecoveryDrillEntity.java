package com.hyrrapp.common.recovery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_recovery_drills")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRecoveryDrillEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drill_id", nullable = false, unique = true, length = 64)
    private String drillId;

    @Column(name = "plan_id", length = 64)
    private String planId;

    @Column(name = "drill_type", nullable = false, length = 64)
    private String drillType;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "measured_duration_seconds", nullable = false)
    private Integer measuredDurationSeconds;

    @Column(name = "selected_recovery_point", length = 64)
    private String selectedRecoveryPoint;

    @Column(name = "rpo_met", nullable = false)
    private Boolean rpoMet;

    @Column(name = "rto_met", nullable = false)
    private Boolean rtoMet;

    @Column(name = "schema_verified", nullable = false)
    private Boolean schemaVerified;

    @Column(name = "data_integrity_verified", nullable = false)
    private Boolean dataIntegrityVerified;

    @Column(name = "operator", nullable = false, length = 128)
    private String operator;

    @Column(name = "approver", length = 128)
    private String approver;

    @Column(name = "diagnostic_log", length = 2000)
    private String diagnosticLog;

    @PrePersist
    public void prePersist() {
        if (startedAt == null) startedAt = OffsetDateTime.now();
        if (status == null) status = "COMPLETED";
        if (operator == null) operator = "system";
        if (rpoMet == null) rpoMet = true;
        if (rtoMet == null) rtoMet = true;
        if (schemaVerified == null) schemaVerified = true;
        if (dataIntegrityVerified == null) dataIntegrityVerified = true;
    }
}

