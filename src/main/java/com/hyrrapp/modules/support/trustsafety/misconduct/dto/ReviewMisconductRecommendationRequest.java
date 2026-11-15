package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewMisconductRecommendationRequest {

    @NotNull(message = "Approval status is required")
    private Boolean approved;

    private String reviewNotes;
}

