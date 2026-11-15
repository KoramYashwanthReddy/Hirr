package com.hyrrapp.common.closure.controller;

import com.hyrrapp.common.closure.dto.*;
import com.hyrrapp.common.closure.service.SupportRoadmapClosureService;
import com.hyrrapp.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/roadmap-closure")
@RequiredArgsConstructor
@Slf4j
public class SupportRoadmapClosureController {

    private final SupportRoadmapClosureService closureService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<RoadmapClosureCatalogDto>> getCatalog() {
        RoadmapClosureCatalogDto catalog = closureService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Roadmap closure catalog retrieved successfully", catalog));
    }

    @GetMapping("/scorecard")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<List<ProductionAcceptanceScorecardDto>>> getScorecard() {
        List<ProductionAcceptanceScorecardDto> scorecard = closureService.getScorecard();
        return ResponseEntity.ok(ApiResponse.success("Production acceptance scorecard retrieved successfully", scorecard));
    }

    @GetMapping("/roadmap-status")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<List<ModuleAuditItemDto>>> getRoadmapStatus() {
        List<ModuleAuditItemDto> status = closureService.getRoadmapStatus();
        return ResponseEntity.ok(ApiResponse.success("120-module roadmap status retrieved successfully", status));
    }

    @GetMapping("/release-gates")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<List<ReleaseGateDto>>> getReleaseGates() {
        List<ReleaseGateDto> gates = closureService.getReleaseGates();
        return ResponseEntity.ok(ApiResponse.success("Release gates retrieved successfully", gates));
    }

    @PostMapping("/release-gates/evaluate")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteReleaseGateChecks()")
    public ResponseEntity<ApiResponse<ReleaseGateDto>> evaluateReleaseGate(
            @Valid @RequestBody ExecuteReleaseGateCheckRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "sre-lead";
        ReleaseGateDto dto = closureService.evaluateReleaseGate(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Release gate evaluated successfully", dto));
    }

    @GetMapping("/release-decisions")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<List<ReleaseDecisionDto>>> getReleaseDecisions() {
        List<ReleaseDecisionDto> decisions = closureService.getReleaseDecisions();
        return ResponseEntity.ok(ApiResponse.success("Release decisions retrieved successfully", decisions));
    }

    @PostMapping("/release-decisions")
    @PreAuthorize("@supportSecurityEvaluator.canAuthorizeReleaseDecision()")
    public ResponseEntity<ApiResponse<ReleaseDecisionDto>> submitReleaseDecision(
            @Valid @RequestBody SubmitReleaseDecisionRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "release-manager";
        String role = authentication != null && !authentication.getAuthorities().isEmpty()
                ? authentication.getAuthorities().iterator().next().getAuthority()
                : "ROLE_SUPER_ADMIN";
        ReleaseDecisionDto dto = closureService.submitReleaseDecision(request, actor, role);
        return ResponseEntity.ok(ApiResponse.success("Release decision ratified successfully", dto));
    }

    @GetMapping("/closure-summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<RoadmapClosureSummaryDto>> getClosureSummary() {
        RoadmapClosureSummaryDto summary = closureService.getClosureSummary();
        return ResponseEntity.ok(ApiResponse.success("Roadmap closure summary retrieved successfully", summary));
    }

    @PostMapping("/certify-closure")
    @PreAuthorize("@supportSecurityEvaluator.canCertifyRoadmapClosure()")
    public ResponseEntity<ApiResponse<RoadmapClosureSummaryDto>> certifyRoadmapClosure(
            @RequestParam(required = false) String summary,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "lead-architect";
        RoadmapClosureSummaryDto result = closureService.certifyRoadmapClosure(actor, summary);
        return ResponseEntity.ok(ApiResponse.success("Roadmap closure certified and frozen successfully", result));
    }

    @GetMapping("/audits")
    @PreAuthorize("@supportSecurityEvaluator.canViewRoadmapClosureDashboard()")
    public ResponseEntity<ApiResponse<List<ClosureAuditDto>>> getAuditLedger() {
        List<ClosureAuditDto> audits = closureService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("Closure audit events retrieved successfully", audits));
    }
}

