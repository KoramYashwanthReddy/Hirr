package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateHealthAssessmentRequest {

    @NotBlank(message = "healthStatus is required")
    private String healthStatus; // HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN

    private String assessmentSource; // MANUAL, RULE_DERIVED, SYSTEM_AGGREGATED

    @NotBlank(message = "assessmentSummary is required")
    private String assessmentSummary;

    private String contributingFactors;

    private String recommendedFollowUp;
}

