package com.hyrrapp.modules.referral.superadmin.killswitch.dto;

import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyControlImpactDto {

    private ReferralEmergencyControlType controlType;
    private EmergencyControlScope scope;
    private Long targetCampaignId;
    private String targetCampaignTitle;
    private String impactSeverity;
    private List<String> blockedOperations;
    private List<String> preservedOperations;
    private String operationalGuidance;
}

