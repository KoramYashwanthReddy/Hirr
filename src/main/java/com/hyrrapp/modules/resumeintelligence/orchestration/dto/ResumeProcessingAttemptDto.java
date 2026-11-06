package com.hyrrapp.modules.resumeintelligence.orchestration.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeProcessingAttemptDto {
    private Long id;
    private Long jobId;
    private ProcessingStageType stageType;
    private int attemptNumber;
    private ProcessingStageStatus status;
    private FailureCategory errorCategory;
    private String errorMessage;
    private long durationMs;
    private String workerId;
    private LocalDateTime executedAt;
}

