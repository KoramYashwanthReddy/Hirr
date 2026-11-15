package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingAttemptDto {
    private String attemptId;
    private String caseId;
    private String playbookId;
    private Integer playbookVersion;
    private String category;
    private String status;
    private String finalOutcome;
    private String outcomeNotes;
    private String initiatingEngineerId;
    private String initiatingEngineerName;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<TroubleshootingStepResultDto> stepResults;
    private TroubleshootingPlaybookDto playbook;
}

