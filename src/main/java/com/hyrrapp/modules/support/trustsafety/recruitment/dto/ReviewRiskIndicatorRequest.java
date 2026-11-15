package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewRiskIndicatorRequest {

    @NotBlank(message = "Review status is required")
    private String reviewStatus; // REVIEWED_RELEVANT, REVIEWED_IRRELEVANT, DISMISSED

    private String reviewerAssessment;

    private String dismissalReason;
}

