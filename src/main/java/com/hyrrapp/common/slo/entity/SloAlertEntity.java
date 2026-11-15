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
@Table(name = "app_slo_alerts")
public class SloAlertEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false, unique = true, length = 64)
    private String alertId;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "slo_id", nullable = false, length = 64)
    private String sloId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "HIGH"; // INFO, WARNING, HIGH, CRITICAL

    @Column(name = "component_name", nullable = false, length = 128)
    private String componentName;

    @Column(name = "state", nullable = false, length = 32)
    @Builder.Default
    private String state = "FIRING"; // FIRING, ACKNOWLEDGED, RESOLVED, SUPPRESSED

    @Column(name = "dedup_fingerprint", nullable = false, length = 64)
    private String dedupFingerprint;

    @Column(name = "observed_value", precision = 10, scale = 2)
    private BigDecimal observedValue;

    @Column(name = "threshold_value", precision = 10, scale = 2)
    private BigDecimal thresholdValue;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private Integer occurrenceCount = 1;

    @Column(name = "fired_at", nullable = false)
    @Builder.Default
    private Instant firedAt = Instant.now();

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "acknowledged_by", length = 128)
    private String acknowledgedBy;

    @Column(name = "resolved_by", length = 128)
    private String resolvedBy;

    @Column(name = "acknowledgment_notes", length = 500)
    private String acknowledgmentNotes;

    @Column(name = "evidence_checksum_sha256", nullable = false, length = 64)
    private String evidenceChecksumSha256;
}

