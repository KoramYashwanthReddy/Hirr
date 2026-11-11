package com.hyrrapp.modules.fraudring.entity;

import com.hyrrapp.modules.fraudring.model.ClusterSeverity;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_ring_detection_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingDetectionRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, unique = true, length = 100)
    private String ruleCode;

    @Column(name = "rule_name", nullable = false)
    private String ruleName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "pattern_category", nullable = false, length = 64)
    private FraudRingPatternCategory patternCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private ClusterSeverity severity = ClusterSeverity.MEDIUM;

    @Column(name = "min_cluster_size", nullable = false)
    @Builder.Default
    private Integer minClusterSize = 3;

    @Column(name = "threshold_value", nullable = false)
    @Builder.Default
    private Double thresholdValue = 1.0;

    @Column(name = "weight", nullable = false)
    @Builder.Default
    private Integer weight = 20;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

