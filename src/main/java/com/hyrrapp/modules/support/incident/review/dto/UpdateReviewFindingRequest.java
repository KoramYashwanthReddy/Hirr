package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateReviewFindingRequest {

    private String findingType;
    private String category;
    private String description;
    private String detailedExplanation;
    private Integer sequenceOrder;
    private String confidenceLevel;
    private Boolean isPrimaryRootCause;
    private String evidenceSummary;
}

