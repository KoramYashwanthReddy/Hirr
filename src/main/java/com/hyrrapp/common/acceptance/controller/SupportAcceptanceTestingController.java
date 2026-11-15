package com.hyrrapp.common.acceptance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.acceptance.dto.*;
import com.hyrrapp.common.acceptance.service.SupportAcceptanceTestingService;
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
 * Enterprise Acceptance Testing Controller (Module 118).
 * Manages Security, Performance, Reliability & Failure-Recovery Acceptance Suites.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/acceptance-testing")
@CrossOrigin(origins = "*", allowedHeaders = "*")
@RequiredArgsConstructor
public class SupportAcceptanceTestingController {

    private final SupportAcceptanceTestingService acceptanceService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<AcceptanceCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested acceptance testing catalog",
                principal != null ? principal.getUsername() : "system");
        AcceptanceCatalogDto catalog = acceptanceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Acceptance testing catalog loaded", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<AcceptanceSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested acceptance dashboard summary",
                principal != null ? principal.getUsername() : "system");
        AcceptanceSummaryDto summary = acceptanceService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Acceptance dashboard summary loaded", summary));
    }

    @GetMapping("/campaigns")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<List<AcceptanceCampaignDto>>> getAllCampaigns(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested all acceptance campaigns",
                principal != null ? principal.getUsername() : "system");
        List<AcceptanceCampaignDto> campaigns = acceptanceService.getAllCampaigns();
        return ResponseEntity.ok(ApiResponse.success("Acceptance campaigns retrieved", campaigns));
    }

    @GetMapping("/campaigns/{campaignId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<AcceptanceCampaignDto>> getCampaign(
            @PathVariable String campaignId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested acceptance campaign: {}",
                principal != null ? principal.getUsername() : "system", campaignId);
        AcceptanceCampaignDto campaign = acceptanceService.getCampaign(campaignId);
        return ResponseEntity.ok(ApiResponse.success("Acceptance campaign retrieved", campaign));
    }

    @GetMapping("/campaigns/{campaignId}/executions")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<List<AcceptanceExecutionDto>>> getCampaignExecutions(
            @PathVariable String campaignId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested executions for campaign: {}",
                principal != null ? principal.getUsername() : "system", campaignId);
        List<AcceptanceExecutionDto> executions = acceptanceService.getCampaignExecutions(campaignId);
        return ResponseEntity.ok(ApiResponse.success("Campaign executions retrieved", executions));
    }

    @GetMapping("/defects")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<List<AcceptanceDefectDto>>> getAllDefects(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested acceptance defect ledger",
                principal != null ? principal.getUsername() : "system");
        List<AcceptanceDefectDto> defects = acceptanceService.getAllDefects();
        return ResponseEntity.ok(ApiResponse.success("Acceptance defects retrieved", defects));
    }

    @PostMapping("/campaigns/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteAcceptanceTesting()")
    public ResponseEntity<ApiResponse<AcceptanceCampaignDto>> triggerCampaign(
            @RequestBody(required = false) TriggerAcceptanceCampaignRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "principal-qa-architect";
        log.info("User [{}] triggered acceptance testing campaign for dimension: {}",
                actor, request != null ? request.getTargetDimension() : "ALL_DIMENSIONS");
        AcceptanceCampaignDto campaign = acceptanceService.triggerAcceptanceCampaign(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Acceptance campaign executed successfully", campaign));
    }

    @GetMapping("/dimensions/scorecards")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<List<DimensionScorecardDto>>> getDimensionScorecards(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested dimension scorecards",
                principal != null ? principal.getUsername() : "system");
        List<DimensionScorecardDto> scorecards = acceptanceService.getDimensionScorecards();
        return ResponseEntity.ok(ApiResponse.success("Dimension scorecards retrieved", scorecards));
    }

    @PostMapping("/benchmark/run")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteAcceptanceTesting()")
    public ResponseEntity<ApiResponse<AcceptanceBenchmarkResultDto>> runBenchmark(
            @RequestParam(required = false, defaultValue = "OLTP_TICKET_LOOKUP") String workflow,
            @RequestParam(required = false, defaultValue = "50") Integer concurrency,
            @RequestParam(required = false, defaultValue = "250.0") Double budgetMs,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] ran performance benchmark on workflow: {}, concurrency: {}, budget: {}ms",
                principal != null ? principal.getUsername() : "system", workflow, concurrency, budgetMs);
        AcceptanceBenchmarkResultDto result = acceptanceService.runBenchmark(workflow, concurrency, budgetMs);
        return ResponseEntity.ok(ApiResponse.success("Performance benchmark completed", result));
    }

    @GetMapping("/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewAcceptanceDashboard()")
    public ResponseEntity<ApiResponse<List<AcceptanceAuditDto>>> getAuditEvents(
            @RequestParam(required = false) String campaignId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested acceptance audit events for campaign: {}",
                principal != null ? principal.getUsername() : "system", campaignId);
        List<AcceptanceAuditDto> events = (campaignId != null && !campaignId.isBlank() && !"ALL".equalsIgnoreCase(campaignId.trim()))
                ? acceptanceService.getAuditEvents(campaignId.trim())
                : acceptanceService.getAllAuditEvents();
        return ResponseEntity.ok(ApiResponse.success("Acceptance audit trail retrieved", events));
    }
}

