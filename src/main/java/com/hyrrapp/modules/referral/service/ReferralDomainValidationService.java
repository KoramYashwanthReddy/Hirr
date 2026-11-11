package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralRuleCategory;
import com.hyrrapp.modules.referral.model.RuleEnforcementLayer;

import java.util.List;

public interface ReferralDomainValidationService {

    ReferralDomainOverviewDto getDomainOverview();

    List<ReferralDomainConceptDto> getDomainConcepts();

    List<ReferralBusinessRuleDto> getBusinessRules(ReferralRuleCategory category, RuleEnforcementLayer layer);

    ReferralBusinessRuleDto getBusinessRuleById(String ruleId);

    List<ReferralPolicyBoundaryDto> getPolicyBoundaries();

    ReferralDomainValidationResultDto validateReferralDomainPayload(ReferralDomainValidationRequest request);
}

