package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveBillingEscalationRequest {

    @NotBlank(message = "Resolution status is required (e.g. RESOLVED, REJECTED)")
    private String status;

    @NotBlank(message = "Resolution notes are required")
    private String resolutionNotes;
}

