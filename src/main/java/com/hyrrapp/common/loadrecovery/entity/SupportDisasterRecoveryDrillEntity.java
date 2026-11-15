package com.hyrrapp.common.loadrecovery.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_disaster_recovery_drills")
public class SupportDisasterRecoveryDrillEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drill_id", nullable = false, unique = true, length = 64)
    private String drillId;

    @Column(name = "experiment_id", nullable = false, length = 64)
    private String experimentId;

    @Column(name = "drill_type", nullable = false, length = 64)
    private String drillType;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "rto_seconds", nullable = false)
    private Double rtoSeconds;

    @Column(name = "rpo_seconds", nullable = false)
    private Double rpoSeconds;

    @Column(name = "checksum_match_percentage", nullable = false)
    private Double checksumMatchPercentage;

    @Column(name = "reconciled_records_count", nullable = false)
    private Long reconciledRecordsCount;

    @Column(name = "orphan_records_detected", nullable = false)
    private Integer orphanRecordsDetected;

    @Column(name = "verification_details", columnDefinition = "TEXT")
    private String verificationDetails;

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;
}

