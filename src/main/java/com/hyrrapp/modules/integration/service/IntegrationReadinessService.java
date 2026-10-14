package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.model.AuditCategory;
import com.hyrrapp.modules.integration.model.AuditSeverity;
import com.hyrrapp.modules.integration.model.IntegrationScope;

import java.util.List;

public interface IntegrationReadinessService {

    /**
     * Retrieve complete readiness audit overview tailored to the authenticated user's role and scope.
     */
    IntegrationReadinessOverviewDto getReadinessOverview(UserPrincipal principal, Long companyId);

    /**
     * Retrieve structured audit findings with role-aware visibility and optional filters.
     */
    List<IntegrationFindingDto> getFindings(UserPrincipal principal, Long companyId, AuditSeverity severity, AuditCategory category, IntegrationScope scope);

    /**
     * Retrieve capability matrix for the requesting user or full matrix for administrators.
     */
    List<RoleCapabilityMatrixItemDto> getCapabilityMatrix(UserPrincipal principal);

    /**
     * Retrieve the comprehensive 32-module Integration Platform roadmap with contracts and dependencies.
     */
    List<IntegrationRoadmapModuleDto> getRoadmapModules();

    /**
     * Execute an on-demand architecture verification audit and persist audit run telemetry.
     */
    AuditExecutionResultDto executeAudit(UserPrincipal principal, Long companyId);
}
