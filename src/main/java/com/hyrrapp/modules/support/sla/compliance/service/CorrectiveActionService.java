package com.hyrrapp.modules.support.sla.compliance.service;

import com.hyrrapp.modules.support.sla.compliance.action.dto.*;

import java.util.List;
import java.util.Optional;

public interface CorrectiveActionService {

    CorrectiveActionDto createAction(CreateCorrectiveActionRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    CorrectiveActionDto updateAction(String actionId, UpdateCorrectiveActionRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    CorrectiveActionDto updateProgress(String actionId, ActionProgressUpdateRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    CorrectiveActionDto completeAction(String actionId, ActionCompletionRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    CorrectiveActionDto verifyAction(String actionId, ActionVerificationRequest request, Long verifierUserId, String verifierName, String verifierRole, String callerCompanyScope);

    CorrectiveActionDto reopenAction(String actionId, String reason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    CorrectiveActionDto cancelAction(String actionId, String reason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    Optional<CorrectiveActionDto> getActionById(String actionId, String callerCompanyScope);

    List<CorrectiveActionDto> getActionsForInvestigation(String investigationId, String callerCompanyScope);

    List<CorrectiveActionDto> listActions(CorrectiveActionStatus status, CorrectiveActionPriority priority, CorrectiveActionCategory category, Long ownerUserId, String investigationId, Boolean overdueOnly, String companyId, int page, int size, String callerCompanyScope);

    List<CorrectiveActionHistoryDto> getActionHistory(String actionId, String callerCompanyScope);
}

