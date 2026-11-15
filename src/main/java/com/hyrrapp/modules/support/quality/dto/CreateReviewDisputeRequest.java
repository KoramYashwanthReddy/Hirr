package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReviewDisputeRequest {

    @NotBlank(message = "disputeReason is required")
    private String disputeReason;

    private String supportingEvidence;
}

