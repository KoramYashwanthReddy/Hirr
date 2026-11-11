package com.hyrrapp.modules.anomaly.entity;

import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import com.hyrrapp.modules.anomaly.model.DataSufficiency;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_anomaly_findings",
        indexes = {
                @Index(name = "idx_ref_anom_fnd_ref", columnList = "finding_reference", unique = true),
                @Index(name = "idx_ref_anom_fnd_subject", columnList = "subject_id"),
                @Index(name = "idx_ref_anom_fnd_company", columnList = "company_id"),
                @Index(name = "idx_ref_anom_fnd_rule", columnList = "rule_code"),
                @Index(name = "idx_ref_anom_fnd_cat", columnList = "anomaly_category"),
                @Index(name = "idx_ref_anom_fnd_severity", columnList = "severity"),
                @Index(name = "idx_ref_anom_fnd_detected", columnList = "detected_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAnomalyFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_reference", nullable = false, unique = true, length = 64)
    private String findingReference;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "subject_type", nullable = false, length = 50)
    @Builder.Default
    private String subjectType = "ACCOUNT";

    @Column(name = "subject_id", nullable = false, length = 100)
    private String subjectId;

    @Column(name = "rule_code", nullable = false, length = 100)
    private String ruleCode;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "anomaly_category", nullable = false, length = 64)
    private AnomalyCategory anomalyCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private AnomalySeverity severity = AnomalySeverity.MEDIUM;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "explanation", columnDefinition = "TEXT", nullable = false)
    private String explanation;

    @Column(name = "evidence_summary", columnDefinition = "TEXT", nullable = false)
    private String evidenceSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_sufficiency", nullable = false, length = 32)
    @Builder.Default
    private DataSufficiency dataSufficiency = DataSufficiency.COMPLETE;

    @Column(name = "observation_window_seconds", nullable = false)
    @Builder.Default
    private Integer observationWindowSeconds = 3600;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "detected_at", nullable = false, updatable = false)
    private LocalDateTime detectedAt;

    @Column(name = "reviewed", nullable = false)
    @Builder.Default
    private Boolean reviewed = false;

    @PrePersist
    public void prePersist() {
        if (detectedAt == null) {
            detectedAt = LocalDateTime.now();
        }
        if (reviewed == null) {
            reviewed = false;
        }
        if (subjectType == null) {
            subjectType = "ACCOUNT";
        }
        if (ruleVersion == null) {
            ruleVersion = 1;
        }
        if (severity == null) {
            severity = AnomalySeverity.MEDIUM;
        }
        if (dataSufficiency == null) {
            dataSufficiency = DataSufficiency.COMPLETE;
        }
        if (observationWindowSeconds == null) {
            observationWindowSeconds = 3600;
        }
    }
}

