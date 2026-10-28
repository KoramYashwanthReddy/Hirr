package com.hyrrapp.modules.jobs.authenticity.dto;

import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRiskAssessmentDto {
    private Long id;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String ruleSetVersion;
    private LocalDateTime assessmentTimestamp;
    private String triggerReason;
    private JobRiskLevel riskLevel;
    private Integer riskScore;
    private Boolean requiresReview;
    private JobRiskAssessmentStatus status;
    private Boolean isOverridden;
    private String overriddenBy;
    private String overrideReason;
    private List<JobRiskRuleTriggerDto> triggeredRules;
}
