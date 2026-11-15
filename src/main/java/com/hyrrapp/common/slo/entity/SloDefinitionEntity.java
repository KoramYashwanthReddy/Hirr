package com.hyrrapp.common.slo.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_slo_objectives")
public class SloDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slo_id", nullable = false, unique = true, length = 64)
    private String sloId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "sli_id", nullable = false, length = 64)
    private String sliId;

    @Column(name = "target_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal targetPercentage = new BigDecimal("99.90");

    @Column(name = "latency_threshold_ms")
    private Integer latencyThresholdMs;

    @Column(name = "measurement_window_days", nullable = false)
    @Builder.Default
    private Integer measurementWindowDays = 30;

    @Column(name = "evaluation_frequency_seconds", nullable = false)
    @Builder.Default
    private Integer evaluationFrequencySeconds = 60;

    @Column(name = "criticality", nullable = false, length = 32)
    @Builder.Default
    private String criticality = "TIER_1_CORE"; // TIER_0_CRITICAL, TIER_1_CORE, TIER_2_OPERATIONAL, TIER_3_REPORTING

    @Column(name = "approval_status", nullable = false, length = 32)
    @Builder.Default
    private String approvalStatus = "PROVISIONAL"; // PROVISIONAL, APPROVED, REJECTED

    @Column(name = "approver", length = 128)
    private String approver;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, MAINTENANCE, DISABLED

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

