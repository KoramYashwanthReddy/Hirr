package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolvePaymentDisputeRequest {

    @NotBlank(message = "Resolution outcome is required")
    private String resolutionOutcome;

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;
}
