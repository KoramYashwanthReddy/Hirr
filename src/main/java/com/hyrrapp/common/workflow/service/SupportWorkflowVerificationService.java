package com.hyrrapp.common.workflow.service;

import com.hyrrapp.common.workflow.dto.*;

import java.util.List;

public interface SupportWorkflowVerificationService {

    WorkflowVerificationCatalogDto getCatalog();

    WorkflowVerificationSummaryDto getDashboardSummary();

    List<WorkflowRoleMatrixDto> getRoleMatrix();

    WorkflowRoleMatrixDto getRole(String roleName);

    List<WorkflowVerificationRunDto> getAllRuns();

    WorkflowVerificationRunDto getRun(String runId);

    List<WorkflowExecutionRecordDto> getRunRecords(String runId);

    WorkflowVerificationRunDto triggerVerificationRun(TriggerVerificationRunRequest request, String actor);

    RolePermissionCheckDto verifyRoleAccess(String roleName, String action);

    TicketLifecycleVerificationDto verifyTicketLifecycleTransition(String fromStatus, String toStatus, String role);

    List<WorkflowVerificationAuditDto> getAuditEvents(String runId);

    List<WorkflowVerificationAuditDto> getAllAuditEvents();
}

