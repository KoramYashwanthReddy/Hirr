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
@Table(name = "app_slo_alert_rules")
public class SloAlertRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false, unique = true, length = 64)
    private String ruleId;

    @Column(name = "slo_id", nullable = false, length = 64)
    private String sloId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "alert_type", nullable = false, length = 64)
    private String alertType; // ERROR_BUDGET_FAST_BURN, ERROR_BUDGET_SLOW_BURN, BUDGET_EXHAUSTED, LATENCY_SPIKE, DEPENDENCY_DEGRADATION

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "HIGH"; // INFO, WARNING, HIGH, CRITICAL

    @Column(name = "window_minutes", nullable = false)
    @Builder.Default
    private Integer windowMinutes = 60;

    @Column(name = "burn_rate_threshold", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal burnRateThreshold = new BigDecimal("1.00");

    @Column(name = "cooldown_minutes", nullable = false)
    @Builder.Default
    private Integer cooldownMinutes = 30;

    @Column(name = "runbook_url", length = 255)
    private String runbookUrl;

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

