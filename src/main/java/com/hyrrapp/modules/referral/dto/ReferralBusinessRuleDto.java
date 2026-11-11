package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralRuleCategory;
import com.hyrrapp.modules.referral.model.RuleEnforcementLayer;
import com.hyrrapp.modules.referral.model.RuleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralBusinessRuleDto {
    private String ruleId;
    private String ruleName;
    private ReferralRuleCategory category;
    private String description;
    private String businessPurpose;
    private RuleEnforcementLayer enforcementLayer;
    private String validationOutcome;
    private String errorCode;
    private String responsibleModule;
    private List<String> dependencies;
    private String testCoverage;
    private RuleStatus status;
}

