package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveReportDraftRequest {

    @NotBlank(message = "Report title is required")
    private String reportTitle;

    private String executiveSummary;
    private String incidentOverview;
    private String rootCauseAnalysis;
    private String impactSummary;
    private String responseEvaluation;
    private String whatWentWell;
    private String whatWentWrong;
    private String whereWeGotLucky;
    private String lessonsLearned;
    private String detectionEvaluation;
    private String containmentEvaluation;
    private String communicationEvaluation;
    private String technicalDetailsJson;
    private String recommendationsJson;
    private String changeLog;
}

