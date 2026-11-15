package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "qip_evidence_references")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceReferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false, unique = true, length = 64)
    private String evidenceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", referencedColumnName = "plan_id", nullable = false)
    private ImprovementPlanEntity plan;

    @Column(name = "objective_id", length = 64)
    private String objectiveId;

    @Column(name = "source_module", nullable = false, length = 32)
    private String sourceModule; // MODULE_88_QUALITY, MODULE_89_CX, SUPPORT_TICKETS

    @Column(name = "source_entity_type", nullable = false, length = 64)
    private String sourceEntityType; // QUALITY_REVIEW, AGENT_SCORECARD, FEEDBACK_RESPONSE, REPEAT_CONTACT

    @Column(name = "source_entity_id", nullable = false, length = 128)
    private String sourceEntityId;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "metric_name", length = 64)
    private String metricName;

    @Column(name = "metric_value", precision = 10, scale = 2)
    private BigDecimal metricValue;

    @Column(name = "measurement_date")
    private LocalDateTime measurementDate;

    @Column(name = "access_restriction", nullable = false, length = 32)
    @Builder.Default
    private String accessRestriction = "CONFIDENTIAL";

    @Column(name = "recorded_by_id", nullable = false)
    private Long recordedById;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

