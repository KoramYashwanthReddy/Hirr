package com.hyrrapp.modules.resumeintelligence.orchestration.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeProcessingJobDto {
    private Long id;
    private String jobKey;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private String workflowType;
    private ProcessingJobStatus status;
    private ProcessingStageType currentStage;
    private int progressPercentage;
    private int totalStagesCount;
    private int completedStagesCount;
    private int retryCount;
    private int maxRetries;
    private LocalDateTime nextRetryAt;
    private FailureCategory lastErrorCategory;
    private String lastErrorMessage;
    private boolean isCancelled;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;
    private List<ResumeProcessingStageDto> stages;
    private List<ResumeProcessingAttemptDto> attempts;
}

