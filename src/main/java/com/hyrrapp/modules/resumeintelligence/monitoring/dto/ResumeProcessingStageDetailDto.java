package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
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
public class ResumeProcessingStageDetailDto {
    private Long id;
    private ProcessingStageType stageType;
    private String displayName;
    private int sequenceOrder;
    private ProcessingStageStatus status;
    private int retryCount;
    private long durationMs;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String sanitizedErrorMessage;
    private String skipReason;
}

