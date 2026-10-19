package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.calendar.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

public interface CalendarAutomationService {

    List<CalendarAutomationRuleDto> listRules(String username, Long companyId, String scope);

    CalendarAutomationRuleDto getRule(Long id, String username);

    CalendarAutomationRuleDto createRule(CreateCalendarAutomationRuleRequest request, String username);

    CalendarAutomationRuleDto updateRule(Long id, UpdateCalendarAutomationRuleRequest request, String username);

    CalendarAutomationRuleDto toggleRule(Long id, String username);

    void deleteRule(Long id, String username);

    CalendarAutomationValidationResponse validateRule(CreateCalendarAutomationRuleRequest request);

    CalendarAutomationPreviewResponse previewRule(CalendarAutomationPreviewRequest request);

    Page<AutomationExecutionResponse> listExecutions(Long ruleId, ExecutionStatus status, Pageable pageable, String username);

    AutomationExecutionResponse retryExecution(Long executionId, String username);

    AutomationExecutionResponse cancelExecution(Long executionId, String username);

    CalendarAutomationSummaryDto getSummary(String username, Long companyId);

    Map<String, Object> getCatalog();
}
