package com.hyrrapp.notification.automation;

import com.hyrrapp.common.api.PageResponse;
import org.springframework.data.domain.Pageable;

public interface NotificationAutomationRuleService {

    AutomationRuleResponse createRule(CreateAutomationRuleRequest request, Long callerTenantId, String createdBy);

    AutomationRuleResponse getRuleById(Long id, Long callerTenantId);

    AutomationRuleResponse updateRule(Long id, UpdateAutomationRuleRequest request, Long callerTenantId);

    AutomationRuleResponse activateRule(Long id, Long callerTenantId);

    AutomationRuleResponse deactivateRule(Long id, Long callerTenantId);

    void deleteRule(Long id, Long callerTenantId);

    PageResponse<AutomationRuleResponse> listRules(Long tenantId, RuleStatus status, Pageable pageable);

    RuleEvaluationTestResponse testRule(Long id, RuleEvaluationTestRequest request, Long callerTenantId);

    PageResponse<AutomationExecutionResponse> getRuleExecutions(Long id, Long callerTenantId, Pageable pageable);
}

