package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralRiskSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralIntegrationRiskDto {
    private String riskId;
    private String title;
    private ReferralRiskSeverity severity;
    private String affectedDomain;
    private String description;
    private String architecturalImpact;
    private String mitigationStrategy;
    private String status;
}

