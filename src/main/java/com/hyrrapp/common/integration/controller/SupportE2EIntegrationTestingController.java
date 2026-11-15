package com.hyrrapp.common.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.integration.dto.*;
import com.hyrrapp.common.integration.service.SupportE2EIntegrationTestingService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise E2E API, UI, Database & Inter-Service Integration Testing Controller (Module 117).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/integration-testing")
@CrossOrigin(origins = "*", allowedHeaders = "*")
@RequiredArgsConstructor
public class SupportE2EIntegrationTestingController {

    private final SupportE2EIntegrationTestingService integrationService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<IntegrationCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested integration architecture catalog",
                principal != null ? principal.getUsername() : "system");
        IntegrationCatalogDto catalog = integrationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Integration testing catalog loaded", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<IntegrationSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested integration dashboard summary",
                principal != null ? principal.getUsername() : "system");
        IntegrationSummaryDto summary = integrationService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Integration dashboard summary loaded", summary));
    }

    @GetMapping("/suites")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<List<IntegrationTestSuiteDto>>> getAllSuites(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested all integration test suites",
                principal != null ? principal.getUsername() : "system");
        List<IntegrationTestSuiteDto> suites = integrationService.getAllSuites();
        return ResponseEntity.ok(ApiResponse.success("Integration test suites retrieved", suites));
    }

    @GetMapping("/suites/{suiteId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<IntegrationTestSuiteDto>> getSuite(
            @PathVariable String suiteId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested integration test suite: {}",
                principal != null ? principal.getUsername() : "system", suiteId);
        IntegrationTestSuiteDto suite = integrationService.getSuite(suiteId);
        return ResponseEntity.ok(ApiResponse.success("Integration test suite retrieved", suite));
    }

    @GetMapping("/suites/{suiteId}/scenarios")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<List<IntegrationTestScenarioDto>>> getSuiteScenarios(
            @PathVariable String suiteId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested scenarios for suite: {}",
                principal != null ? principal.getUsername() : "system", suiteId);
        List<IntegrationTestScenarioDto> scenarios = integrationService.getSuiteScenarios(suiteId);
        return ResponseEntity.ok(ApiResponse.success("Integration test scenarios retrieved", scenarios));
    }

    @PostMapping("/suites/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteIntegrationTests()")
    public ResponseEntity<ApiResponse<IntegrationTestSuiteDto>> triggerSuite(
            @RequestBody(required = false) TriggerIntegrationSuiteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-integration-lead";
        log.info("User [{}] triggered integration test suite for boundary: {}",
                actor, request != null ? request.getTargetBoundary() : "ALL_BOUNDARIES");
        IntegrationTestSuiteDto suite = integrationService.triggerIntegrationSuite(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Integration test suite executed successfully", suite));
    }

    @GetMapping("/boundaries/health")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<List<BoundaryHealthDto>>> getBoundaryHealth(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested integration boundary health",
                principal != null ? principal.getUsername() : "system");
        List<BoundaryHealthDto> boundaries = integrationService.getBoundaryHealth();
        return ResponseEntity.ok(ApiResponse.success("Integration boundary health retrieved", boundaries));
    }

    @PostMapping("/boundaries/assert")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<IntegrationAssertionResultDto>> executeBoundaryAssertion(
            @RequestParam String boundaryKey,
            @RequestParam(required = false, defaultValue = "false") boolean simulateFailure,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] executed boundary assertion test on: {}, simulateFailure={}",
                principal != null ? principal.getUsername() : "system", boundaryKey, simulateFailure);
        IntegrationAssertionResultDto result = integrationService.executeBoundaryAssertion(boundaryKey, simulateFailure);
        return ResponseEntity.ok(ApiResponse.success("Boundary assertion evaluated", result));
    }

    @GetMapping("/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrationDashboard()")
    public ResponseEntity<ApiResponse<List<IntegrationAuditDto>>> getAuditEvents(
            @RequestParam(required = false) String suiteId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested integration audit events for suite: {}",
                principal != null ? principal.getUsername() : "system", suiteId);
        List<IntegrationAuditDto> events = (suiteId != null && !suiteId.isBlank() && !"ALL".equalsIgnoreCase(suiteId.trim()))
                ? integrationService.getAuditEvents(suiteId.trim())
                : integrationService.getAllAuditEvents();
        return ResponseEntity.ok(ApiResponse.success("Integration audit trail retrieved", events));
    }
}

