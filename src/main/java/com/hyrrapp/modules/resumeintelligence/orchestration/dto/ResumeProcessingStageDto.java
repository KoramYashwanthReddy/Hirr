package com.hyrrapp.modules.resumeintelligence.orchestration.dto;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeProcessingStageDto {
    private Long id;
    private Long jobId;
    private ProcessingStageType stageType;
    private String stageDisplayName;
    private int sequenceOrder;
    private ProcessingStageStatus status;
    private int retryCount;
    private long durationMs;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private String skipReason;
    private Set<String> prerequisites;
    private String diagnosticsJson;
}

