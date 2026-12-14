package com.hyrrapp.modules.jobs.authenticity.document;

import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskSnapshot {


    private Long id;

    private Long jobId;

    @Builder.Default
    private String ruleSetVersion = "v1.0";

    @Builder.Default
    private LocalDateTime assessmentTimestamp = LocalDateTime.now();

    private String triggerReason;


    @Builder.Default
    private JobRiskLevel riskLevel = JobRiskLevel.LOW;

    @Builder.Default
    private Integer riskScore = 0;

    @Builder.Default
    private Boolean requiresReview = false;

    private String triggeredRulesJson;


    @Builder.Default
    private JobRiskAssessmentStatus status = JobRiskAssessmentStatus.EVALUATED;

    @Builder.Default
    private Boolean isOverridden = false;

    private String overriddenBy;

    private String overrideReason;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected void onCreate() {
        if (this.assessmentTimestamp == null) this.assessmentTimestamp = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.updatedAt == null) this.updatedAt = LocalDateTime.now();
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
