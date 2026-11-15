package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjudicateDisputeRequest {

    @NotBlank(message = "adjudicationOutcome is required")
    private String adjudicationOutcome; // UPHELD_ORIGINAL, SCORE_REVISED, REVIEW_OVERTURNED, CANCELLED

    private String adjudicationNotes;

    private Double revisedScore; // Optional revised score if revised
}

