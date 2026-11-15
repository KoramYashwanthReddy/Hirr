package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityCriterionResponseDto {
    private String responseId;
    private String reviewId;
    private String criterionId;
    private String criterionTitle;
    private String criterionCategory;
    private String responseValue;
    private Double awardedPoints;
    private Double maxPoints;
    private Boolean isNotApplicable;
    private Boolean criticalFailureFlag;
    private String evidenceReference;
    private String evidenceSummary;
    private String reviewerComment;
    private LocalDateTime createdAt;
}

