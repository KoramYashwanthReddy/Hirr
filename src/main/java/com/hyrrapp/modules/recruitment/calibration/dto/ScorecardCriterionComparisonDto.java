package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScorecardCriterionComparisonDto {

    private Long criterionId;
    private String criterionName;
    private String category;
    private String description;
    private Integer scaleMin;
    private Integer scaleMax;
    private boolean requiresWrittenEvidence;
    private String verdict; // CriterionComparisonVerdict
    private String disparityDetails;
    private List<ReviewerAssessmentItemDto> reviewerAssessments;
}
