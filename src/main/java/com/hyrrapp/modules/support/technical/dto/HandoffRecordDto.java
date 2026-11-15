package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HandoffRecordDto {

    private Long id;
    private String handoffId;
    private String caseId;
    private String fromEngineerId;
    private String fromEngineerName;
    private String fromTeamId;
    private String fromTeamName;
    private String toEngineerId;
    private String toEngineerName;
    private String toTeamId;
    private String toTeamName;
    private String reason;
    private String investigationSummary;
    private String outstandingQuestions;
    private String status; // PENDING, ACCEPTED, REJECTED, COMPLETED
    private String initiatedBy;
    private String responseNotes;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}

