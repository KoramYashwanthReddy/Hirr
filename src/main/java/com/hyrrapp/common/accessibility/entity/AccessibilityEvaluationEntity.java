package com.hyrrapp.common.accessibility.entity;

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
@Table(name = "app_accessibility_evaluations")
public class AccessibilityEvaluationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_id", nullable = false, unique = true, length = 64)
    private String evaluationId;

    @Column(name = "evaluation_type", nullable = false, length = 32)
    @Builder.Default
    private String evaluationType = "AUTOMATED_SCAN"; // AUTOMATED_SCAN, MANUAL_AUDIT, ASSISTIVE_TECH_VERIFICATION

    @Column(name = "scope_url", nullable = false, length = 255)
    private String scopeUrl;

    @Column(name = "page_name", nullable = false, length = 128)
    private String pageName;

    @Column(name = "wcag_conformance_level", nullable = false, length = 8)
    @Builder.Default
    private String wcagConformanceLevel = "AA";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "COMPLETED"; // SCHEDULED, IN_PROGRESS, COMPLETED, FAILED

    @Column(name = "total_rules_evaluated", nullable = false)
    @Builder.Default
    private Integer totalRulesEvaluated = 0;

    @Column(name = "passed_rules_count", nullable = false)
    @Builder.Default
    private Integer passedRulesCount = 0;

    @Column(name = "failed_rules_count", nullable = false)
    @Builder.Default
    private Integer failedRulesCount = 0;

    @Column(name = "warning_rules_count", nullable = false)
    @Builder.Default
    private Integer warningRulesCount = 0;

    @Column(name = "compliance_score_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal complianceScorePercent = new BigDecimal("100.00");

    @Column(name = "evaluator", nullable = false, length = 128)
    @Builder.Default
    private String evaluator = "system";

    @Column(name = "evaluated_at", nullable = false)
    @Builder.Default
    private Instant evaluatedAt = Instant.now();

    @Column(name = "evidence_checksum_sha256", nullable = false, length = 64)
    private String evidenceChecksumSha256;

    @Column(name = "summary_notes", length = 1000)
    private String summaryNotes;
}

