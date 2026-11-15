package com.hyrrapp.modules.support.automation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.automation.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AutomationExecutionService {

    ExecutionResultDto executeRule(String ruleId, ExecutionRequest request, UserPrincipal principal);

    DryRunResultDto dryRun(String ruleId, ExecutionRequest request, UserPrincipal principal);

    List<ExecutionResultDto> processEvent(String triggerType, String eventId, String targetRef, String companyId, String correlationId, int chainDepth);

    ExecutionResultDto getExecution(String executionId);

    Page<ExecutionResultDto> searchExecutions(String ruleId, String companyId, String targetRef, String overallOutcome, Pageable pageable);

    List<ActionExecutionDto> getActionExecutions(String executionId);

    default ExecutionResultDto retryExecution(String executionId, UserPrincipal principal) {
        throw new UnsupportedOperationException("retryExecution not implemented");
    }

    default ExecutionResultDto cancelExecution(String executionId, String reason, UserPrincipal principal) {
        throw new UnsupportedOperationException("cancelExecution not implemented");
    }

    default List<AutomationEscalationRecordDto> getEscalationRecords(String companyId, String ticketReference) {
        return java.util.Collections.emptyList();
    }
}

