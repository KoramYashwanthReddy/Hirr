package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingRetryResultDto {
    private Long jobId;
    private String jobKey;
    private String correlationId;
    private ProcessingJobStatus previousStatus;
    private ProcessingJobStatus newStatus;
    private int retryCount;
    private int resetStagesCount;
    private String message;
    private LocalDateTime requeuedAt;
}

