package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateReproductionReportRequest {
    private String title;
    private String problemSummary;
    private String preconditions;
    private String reproductionOutcome;
    private String frequency;
    private String severity;
    private String environment;
    private String appVersion;
    private String suspectedComponent;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String verificationNotes;
    private String status;
}

