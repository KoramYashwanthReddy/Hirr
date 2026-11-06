package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingJobSummaryDto {
    private Long id;
    private String jobKey;
    private String correlationId;
    private Long documentId;
    private String candidateIdMasked;
    private String workflowType;
    private ProcessingJobStatus status;
    private ProcessingStageType currentStage;
    private String currentStageDisplayName;
    private int progressPercentage;
    private int completedStagesCount;
    private int totalStagesCount;
    private int retryCount;
    private int maxRetries;
    private long durationMs;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private FailureCategory lastErrorCategory;
    private String sanitizedErrorMessage;
    private boolean isRetryEligible;
}

