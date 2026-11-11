package com.hyrrapp.modules.fraudgovernance.entity;

import com.hyrrapp.modules.fraudgovernance.model.ValidationStatus;
import com.hyrrapp.modules.fraudgovernance.model.ValidationType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_rule_validation_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRuleValidationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_reference", nullable = false, unique = true, length = 64)
    private String runReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_version_id", nullable = false)
    private FraudRuleVersionEntity ruleVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_type", nullable = false, length = 32)
    private ValidationType validationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ValidationStatus status;

    @Column(name = "dataset_scope", length = 128)
    private String datasetScope;

    @Column(name = "alerts_generated", nullable = false)
    @Builder.Default
    private Integer alertsGenerated = 0;

    @Column(name = "diff_summary", columnDefinition = "TEXT")
    private String diffSummary;

    @Column(name = "metrics_json", columnDefinition = "TEXT")
    private String metricsJson;

    @Column(name = "executed_by_user_id")
    private Long executedByUserId;

    @CreationTimestamp
    @Column(name = "executed_at", nullable = false, updatable = false)
    private LocalDateTime executedAt;
}

