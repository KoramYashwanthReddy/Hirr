package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosticCaseSummaryDto {

    private String caseId;
    private String caseReference;
    private String ticketReference;
    private String title;
    private String category;
    private String severity;
    private String priority;
    private String status;
    private String assignedEngineerName;
    private String owningTeamName;
    private String environment;
    private String reproductionStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

