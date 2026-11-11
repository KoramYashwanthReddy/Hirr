package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralComponentStatus;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralIntegrationComponentDto {
    private String id;
    private String name;
    private ReferralIntegrationCategory category;
    private String existingComponentReference;
    private ReferralComponentStatus status;
    private String responsibility;
    private List<String> reusedEntities;
    private List<String> requiredApis;
    private String tenantIsolationRequirement;
    private String securityRequirement;
    private String verificationEvidence;
    private String remediationRequired;
}

