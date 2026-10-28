package com.hyrrapp.modules.jobs.authenticity.entity;

import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "job_risk_assessments",
        indexes = {
                @Index(name = "idx_job_risk_assessments_job_id", columnList = "job_id"),
                @Index(name = "idx_job_risk_assessments_risk_level", columnList = "risk_level"),
                @Index(name = "idx_job_risk_assessments_requires_review", columnList = "requires_review"),
                @Index(name = "idx_job_risk_assessments_status", columnList = "status"),
                @Index(name = "idx_job_risk_assessments_timestamp", columnList = "assessment_timestamp")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobRiskAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "rule_set_version", nullable = false, length = 50)
    @Builder.Default
    private String ruleSetVersion = "v1.0";

    @Column(name = "assessment_timestamp", nullable = false)
    @Builder.Default
    private LocalDateTime assessmentTimestamp = LocalDateTime.now();

    @Column(name = "trigger_reason")
    private String triggerReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 50)
    @Builder.Default
    private JobRiskLevel riskLevel = JobRiskLevel.LOW;

    @Column(name = "risk_score", nullable = false)
    @Builder.Default
    private Integer riskScore = 0;

    @Column(name = "requires_review", nullable = false)
    @Builder.Default
    private Boolean requiresReview = false;

    @Column(name = "triggered_rules_json", columnDefinition = "TEXT")
    private String triggeredRulesJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private JobRiskAssessmentStatus status = JobRiskAssessmentStatus.EVALUATED;

    @Column(name = "is_overridden", nullable = false)
    @Builder.Default
    private Boolean isOverridden = false;

    @Column(name = "overridden_by")
    private String overriddenBy;

    @Column(name = "override_reason", length = 1000)
    private String overrideReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.assessmentTimestamp == null) this.assessmentTimestamp = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.updatedAt == null) this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
