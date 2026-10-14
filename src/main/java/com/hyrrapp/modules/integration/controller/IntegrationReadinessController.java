package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.model.AuditCategory;
import com.hyrrapp.modules.integration.model.AuditSeverity;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.service.IntegrationReadinessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/readiness")
@RequiredArgsConstructor
public class IntegrationReadinessController {

    private final IntegrationReadinessService readinessService;
    private final IntegrationAuthorizationService authorizationService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<IntegrationReadinessOverviewDto>> getReadinessOverview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId) {

        validatePrincipal(principal);
        validateCompanyAccess(principal, companyId);

        IntegrationReadinessOverviewDto overview = readinessService.getReadinessOverview(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Integration architecture readiness overview retrieved successfully", overview));
    }

    @GetMapping("/findings")
    public ResponseEntity<ApiResponse<List<IntegrationFindingDto>>> getFindings(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) AuditSeverity severity,
            @RequestParam(required = false) AuditCategory category,
            @RequestParam(required = false) IntegrationScope scope) {

        validatePrincipal(principal);
        validateCompanyAccess(principal, companyId);

        List<IntegrationFindingDto> findings = readinessService.getFindings(principal, companyId, severity, category, scope);
        return ResponseEntity.ok(ApiResponse.success("Integration audit findings retrieved successfully", findings));
    }

    @GetMapping("/matrix")
    public ResponseEntity<ApiResponse<List<RoleCapabilityMatrixItemDto>>> getCapabilityMatrix(
            @AuthenticationPrincipal UserPrincipal principal) {

        validatePrincipal(principal);

        List<RoleCapabilityMatrixItemDto> matrix = readinessService.getCapabilityMatrix(principal);
        return ResponseEntity.ok(ApiResponse.success("Role-to-capability matrix retrieved successfully", matrix));
    }

    @GetMapping("/roadmap")
    public ResponseEntity<ApiResponse<List<IntegrationRoadmapModuleDto>>> getRoadmap(
            @AuthenticationPrincipal UserPrincipal principal) {

        validatePrincipal(principal);

        List<IntegrationRoadmapModuleDto> roadmap = readinessService.getRoadmapModules();
        return ResponseEntity.ok(ApiResponse.success("32-module integration roadmap retrieved successfully", roadmap));
    }

    @PostMapping("/audit")
    public ResponseEntity<ApiResponse<AuditExecutionResultDto>> executeAudit(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId) {

        validatePrincipal(principal);
        validateCompanyAccess(principal, companyId);

        AuditExecutionResultDto result = readinessService.executeAudit(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Integration architecture audit executed successfully", result));
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required: Access denied to integration platform readiness");
        }
    }

    private void validateCompanyAccess(UserPrincipal principal, Long companyId) {
        if (companyId != null) {
            boolean canAccess = authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, companyId);
            if (!canAccess) {
                log.warn("Cross-company tenant access violation attempt: User {} attempted to access company {}",
                        principal.getUsername(), companyId);
                throw new AccessDeniedException("Access denied: You are not authorized to access integrations for company ID: " + companyId);
            }
        }
    }
}
