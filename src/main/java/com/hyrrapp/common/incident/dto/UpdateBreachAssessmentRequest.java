package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBreachAssessmentRequest {

    @NotBlank(message = "Breach status is required")
    private String breachStatus;

    private String affectedDataCategories;

    private Integer estimatedAccountsAffected;

    private String affectedTenantIds;

    private String exposureMechanism;

    private Boolean exfiltrationConfirmed;

    private String potentialConsequences;

    private String mitigatingControls;

    private Boolean notificationReviewRequired;
}

