package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateReferralFindingRequest {

    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    private ReferralIntegrationCategory category;

    private ReferralFindingSeverity severity;

    private ReferralFindingStatus status;

    @Size(max = 150, message = "Affected component must not exceed 150 characters")
    private String affectedComponent;

    private String description;

    private String supportingEvidence;

    private String remediationPlan;

    private String assignedOwner;
}

