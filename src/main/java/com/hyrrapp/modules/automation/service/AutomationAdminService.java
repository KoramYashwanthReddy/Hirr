package com.hyrrapp.modules.automation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AutomationAdminService {

    List<AutomationRuleResponse> getAllRules();

    AutomationRuleResponse getRuleById(Long id);

    AutomationRuleResponse createRule(AutomationRuleRequest request);

    AutomationRuleResponse setRuleEnabled(Long id, boolean enabled);

    PageResponse<AutomationExecutionResponse> getExecutions(ExecutionStatus status, Pageable pageable);

    AutomationExecutionResponse retryExecution(Long executionId);
}
