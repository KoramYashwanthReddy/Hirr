package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewEnforcementRecommendationRequest {

    @NotNull(message = "Approval status is required")
    private Boolean approved;

    @NotBlank(message = "Decision reason is required")
    private String decisionReason;
}

