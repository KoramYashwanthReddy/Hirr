package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingStepResultDto {
    private String resultId;
    private String attemptId;
    private String stepId;
    private Integer stepOrder;
    private String outcome;
    private String engineerNotes;
    private String recordedBy;
    private LocalDateTime recordedAt;
}

