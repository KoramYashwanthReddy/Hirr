package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.AnalysisRunStatus;
import com.hyrrapp.modules.fraudring.model.AnalysisRunTrigger;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingAnalysisRunDto {
    private Long id;
    private String runReference;
    private Long companyId;
    private AnalysisRunTrigger triggerType;
    private AnalysisRunStatus status;
    private Integer nodesEvaluated;
    private Integer edgesEvaluated;
    private Integer clustersFound;
    private Long durationMs;
    private String errorMessage;
    private Long triggeredByUserId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}

