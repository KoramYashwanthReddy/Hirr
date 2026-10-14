package com.hyrrapp.modules.integration.environment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.*;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigComparisonService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentHealthService;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/environments")
@RequiredArgsConstructor
public class IntegrationEnvironmentController {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentHealthService healthService;
    private final IntegrationConfigComparisonService comparisonService;
    private final IntegrationConfigAuditService auditService;

    @GetMapping
    public ApiResponse<List<IntegrationEnvironmentDto>> listEnvironments(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return ApiResponse.success(environmentService.listEnvironments(principal));
    }

    @GetMapping("/{id}")
    public ApiResponse<IntegrationEnvironmentDto> getEnvironment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        requireAuth(principal);
        return ApiResponse.success(environmentService.getEnvironmentById(principal, id));
    }

    @PostMapping
    public ApiResponse<IntegrationEnvironmentDto> createEnvironment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateEnvironmentRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(environmentService.createEnvironment(principal, request));
    }

    @PutMapping("/{id}")
    public ApiResponse<IntegrationEnvironmentDto> updateEnvironment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateEnvironmentRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(environmentService.updateEnvironment(principal, id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> archiveEnvironment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        requireAuth(principal);
        environmentService.archiveEnvironment(principal, id);
        return ApiResponse.success("Environment archived successfully", null);
    }

    @GetMapping("/health")
    public ApiResponse<EnvironmentHealthSummaryDto> getHealthSummary(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return ApiResponse.success(healthService.getHealthSummary(principal));
    }

    @GetMapping("/compare")
    public ApiResponse<EnvironmentComparisonDto> compareEnvironments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam Long sourceEnvId,
            @RequestParam Long targetEnvId,
            @RequestParam(required = false) Long instanceId
    ) {
        requireAuth(principal);
        return ApiResponse.success(comparisonService.compareEnvironments(principal, sourceEnvId, targetEnvId, instanceId));
    }

    @GetMapping("/audits")
    public ApiResponse<Page<ConfigAuditRecordDto>> getAudits(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        requireAuth(principal);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 100));
        return ApiResponse.success(auditService.getRecentAudits(PageRequest.of(boundedPage, boundedSize)));
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required");
        }
    }
}
