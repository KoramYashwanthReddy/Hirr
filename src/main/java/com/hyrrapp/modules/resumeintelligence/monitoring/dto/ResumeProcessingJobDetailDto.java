package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingJobDetailDto {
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
    private String leaseWorkerId;
    private LocalDateTime leaseExpiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;
    private FailureCategory lastErrorCategory;
    private String sanitizedErrorMessage;
    private boolean isRetryEligible;
    private String retryIneligibleReason;

    @Builder.Default
    private List<ResumeProcessingStageDetailDto> stages = new ArrayList<>();

    @Builder.Default
    private List<ResumeProcessingAttemptDetailDto> attempts = new ArrayList<>();
}

