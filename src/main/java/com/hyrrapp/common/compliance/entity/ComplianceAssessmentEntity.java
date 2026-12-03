package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity(name = "AppComplianceAssessmentEntity")
@Table(name = "app_compliance_assessments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", length = 60, nullable = false, unique = true)
    private String assessmentId;

    @Column(name = "framework_id", length = 60, nullable = false)
    private String frameworkId;

    @Column(name = "scope", length = 100, nullable = false)
    @Builder.Default
    private String scope = "ENTERPRISE_PLATFORM";

    @Column(name = "total_controls_evaluated", nullable = false)
    @Builder.Default
    private Integer totalControlsEvaluated = 0;

    @Column(name = "passed_controls_count", nullable = false)
    @Builder.Default
    private Integer passedControlsCount = 0;

    @Column(name = "failed_controls_count", nullable = false)
    @Builder.Default
    private Integer failedControlsCount = 0;

    @Column(name = "inconclusive_controls_count", nullable = false)
    @Builder.Default
    private Integer inconclusiveControlsCount = 0;

    @Column(name = "compliance_score", precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal complianceScore = BigDecimal.ZERO;

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "executed_by", length = 100, nullable = false)
    private String executedBy;

    @Column(name = "executed_at", nullable = false)
    @Builder.Default
    private Instant executedAt = Instant.now();
}

