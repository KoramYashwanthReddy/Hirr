package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProblemStatsResponse {

    private long totalProblems;
    private long openProblems;
    private long underAssessmentProblems;
    private long rootCauseConfirmedProblems;
    private long workaroundAvailableProblems;
    private long resolvedProblems;
    private long closedProblems;

    private long sev1Count;
    private long sev2Count;
    private long sev3Count;
    private long sev4Count;

    private long totalDetectionCandidates;
    private long newDetectionCandidates;
    private long confirmedPatternCandidates;
}
