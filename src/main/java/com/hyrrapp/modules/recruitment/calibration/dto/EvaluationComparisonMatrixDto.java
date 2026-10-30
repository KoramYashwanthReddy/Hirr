package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationComparisonMatrixDto {

    private Long applicationId;
    private Long scorecardId;
    private String scorecardName;
    private int totalCriteriaCount;
    private int agreementsCount;
    private int minorVariancesCount;
    private int materialDisagreementsCount;
    private int missingEvaluationsCount;
    private List<ScorecardCriterionComparisonDto> criteria;
}
