package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBillingInvestigationRequest {

    @NotBlank(message = "Investigation type is required")
    private String investigationType;

    @NotBlank(message = "Diagnostic findings are required")
    private String diagnosticFindings;

    private String discrepancyDetails;

    private String recommendedAction;

    private Boolean correctiveActionExecuted;

    private String actionResultSummary;
}

