package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReferralFindingRequest {

    @NotBlank(message = "Finding code is required")
    @Size(max = 50, message = "Finding code must not exceed 50 characters")
    private String findingCode;

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @NotNull(message = "Category is required")
    private ReferralIntegrationCategory category;

    @NotNull(message = "Severity is required")
    private ReferralFindingSeverity severity;

    @NotBlank(message = "Affected component is required")
    @Size(max = 150, message = "Affected component must not exceed 150 characters")
    private String affectedComponent;

    @NotBlank(message = "Description is required")
    private String description;

    private String supportingEvidence;

    private String remediationPlan;

    private String assignedOwner;
}

