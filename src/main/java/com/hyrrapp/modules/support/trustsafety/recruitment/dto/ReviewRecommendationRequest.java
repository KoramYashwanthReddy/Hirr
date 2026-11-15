package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewRecommendationRequest {

    @NotBlank(message = "Decision is required")
    private String decision; // APPROVE, REJECT

    private String reviewDecisionNotes;
}

