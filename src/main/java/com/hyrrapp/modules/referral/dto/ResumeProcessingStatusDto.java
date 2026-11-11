package com.hyrrapp.modules.referral.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeProcessingStatusDto {

    private Long submissionId;
    private Long candidateUserId;
    private Long companyId;
    private Long documentId;
    private Integer resumeVersion;
    private String processingJobId;
    private ResumeProcessingIntegrationStatus status;
    private Integer progressPercentage;
    private String currentStage;
    private String failureReason;
    private Integer canonicalSkillsCount;
    private Double qualityScore;
    private LocalDateTime lastProcessedAt;
    private boolean canRetry;
    private boolean isActive;
}

