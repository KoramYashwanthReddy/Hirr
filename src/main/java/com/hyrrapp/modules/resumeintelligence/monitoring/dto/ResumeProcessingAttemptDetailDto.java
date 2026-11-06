package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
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
public class ResumeProcessingAttemptDetailDto {
    private Long id;
    private ProcessingStageType stageType;
    private int attemptNumber;
    private ProcessingStageStatus status;
    private FailureCategory errorCategory;
    private String sanitizedErrorMessage;
    private long durationMs;
    private String workerId;
    private LocalDateTime executedAt;
}

