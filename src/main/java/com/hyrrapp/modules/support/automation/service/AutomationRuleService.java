package com.hyrrapp.modules.support.automation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.automation.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AutomationRuleService {

    Page<AutomationRuleDto> searchRules(String companyId, String status, String triggerType, Pageable pageable);

    AutomationRuleDto getRule(String ruleId);

    AutomationRuleDto createDraft(CreateRuleRequest request, UserPrincipal principal);

    AutomationRuleDto updateDraft(String ruleId, UpdateRuleRequest request, UserPrincipal principal);

    RuleValidationResultDto validateRule(String ruleId);

    AutomationRuleDto submitForApproval(String ruleId, UserPrincipal principal);

    AutomationRuleDto reviewRule(String ruleId, ReviewRuleRequest request, UserPrincipal principal);

    AutomationRuleDto publishRule(String ruleId, PublishRuleRequest request, UserPrincipal principal);

    AutomationRuleDto pauseRule(String ruleId, UserPrincipal principal);

    AutomationRuleDto resumeRule(String ruleId, UserPrincipal principal);

    AutomationRuleDto retireRule(String ruleId, UserPrincipal principal);

    default AutomationRuleDto cloneRule(String ruleId, String newRuleName, UserPrincipal principal) {
        throw new UnsupportedOperationException("cloneRule not implemented");
    }

    List<AutomationRuleVersionDto> getRuleVersions(String ruleId);

    AutomationRuleVersionDto getRuleVersion(String ruleId, int versionNumber);

    List<AutomationRuleApprovalDto> getRuleApprovals(String ruleId);
}

