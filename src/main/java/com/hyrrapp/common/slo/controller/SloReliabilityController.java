package com.hyrrapp.common.slo.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.slo.dto.*;
import com.hyrrapp.common.slo.service.SloReliabilityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/slo")
@RequiredArgsConstructor
public class SloReliabilityController {

    private final SloReliabilityService sloService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<SloCatalogDto>> getCatalog() {
        SloCatalogDto catalog = sloService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("SLO governance catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<SloSummaryDto>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        SloSummaryDto summary = sloService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("SLO summary metrics retrieved successfully", summary));
    }

    @GetMapping("/slis")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<List<SliDefinitionDto>>> listSlis(
            @RequestParam(required = false) String workflow,
            @RequestParam(required = false) String measurementType,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SliDefinitionDto> slis = sloService.listSlis(workflow, measurementType);
        return ResponseEntity.ok(ApiResponse.success("SLIs retrieved successfully", slis));
    }

    @GetMapping("/slis/{sliId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<SliDefinitionDto>> getSliById(
            @PathVariable String sliId,
            @AuthenticationPrincipal UserPrincipal principal) {
        SliDefinitionDto sli = sloService.getSliById(sliId);
        return ResponseEntity.ok(ApiResponse.success("SLI retrieved successfully", sli));
    }

    @PostMapping("/slis")
    @PreAuthorize("@supportSecurityEvaluator.canManageSloConfiguration()")
    public ResponseEntity<ApiResponse<SliDefinitionDto>> createSli(
            @Valid @RequestBody CreateSliRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        SliDefinitionDto created = sloService.createSli(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SLI created successfully", created));
    }

    @GetMapping("/slos")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<List<SloDefinitionDto>>> listSlos(
            @RequestParam(required = false) String approvalStatus,
            @RequestParam(required = false) String criticality,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SloDefinitionDto> slos = sloService.listSlos(approvalStatus, criticality, status);
        return ResponseEntity.ok(ApiResponse.success("SLOs retrieved successfully", slos));
    }

    @GetMapping("/slos/{sloId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<SloDefinitionDto>> getSloById(
            @PathVariable String sloId,
            @AuthenticationPrincipal UserPrincipal principal) {
        SloDefinitionDto slo = sloService.getSloById(sloId);
        return ResponseEntity.ok(ApiResponse.success("SLO retrieved successfully", slo));
    }

    @PostMapping("/slos")
    @PreAuthorize("@supportSecurityEvaluator.canManageSloConfiguration()")
    public ResponseEntity<ApiResponse<SloDefinitionDto>> createSlo(
            @Valid @RequestBody CreateSloRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        SloDefinitionDto created = sloService.createSlo(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SLO created in PROVISIONAL state", created));
    }

    @PostMapping("/slos/{sloId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveSloTarget()")
    public ResponseEntity<ApiResponse<SloDefinitionDto>> approveSlo(
            @PathVariable String sloId,
            @Valid @RequestBody ApproveSloRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        SloDefinitionDto approved = sloService.approveSlo(sloId, request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SLO approval status updated", approved));
    }

    @GetMapping("/evaluations")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<List<SloEvaluationDto>>> listEvaluations(
            @RequestParam(required = false) String sloId,
            @RequestParam(required = false) String reliabilityState,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SloEvaluationDto> evals = sloService.listEvaluations(sloId, reliabilityState);
        return ResponseEntity.ok(ApiResponse.success("SLO evaluations retrieved successfully", evals));
    }

    @PostMapping("/evaluations/evaluate")
    @PreAuthorize("@supportSecurityEvaluator.canManageSloConfiguration()")
    public ResponseEntity<ApiResponse<SloEvaluationDto>> evaluateSlo(
            @Valid @RequestBody EvaluateSloRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        SloEvaluationDto eval = sloService.evaluateSlo(request, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("SLO evaluation completed successfully", eval));
    }

    @GetMapping("/alert-rules")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<List<SloAlertRuleDto>>> listAlertRules(
            @RequestParam(required = false) String sloId,
            @RequestParam(required = false) String severity,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SloAlertRuleDto> rules = sloService.listAlertRules(sloId, severity);
        return ResponseEntity.ok(ApiResponse.success("Alert rules retrieved successfully", rules));
    }

    @GetMapping("/alerts")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<List<SloAlertDto>>> listAlerts(
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String sloId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SloAlertDto> alerts = sloService.listAlerts(state, severity, sloId);
        return ResponseEntity.ok(ApiResponse.success("Operational alerts retrieved successfully", alerts));
    }

    @GetMapping("/alerts/{alertId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<SloAlertDto>> getAlertById(
            @PathVariable String alertId,
            @AuthenticationPrincipal UserPrincipal principal) {
        SloAlertDto alert = sloService.getAlertById(alertId);
        return ResponseEntity.ok(ApiResponse.success("Operational alert retrieved successfully", alert));
    }

    @PostMapping("/alerts/{alertId}/acknowledge")
    @PreAuthorize("@supportSecurityEvaluator.canManageSloAlerts()")
    public ResponseEntity<ApiResponse<SloAlertDto>> acknowledgeAlert(
            @PathVariable String alertId,
            @RequestBody(required = false) AcknowledgeAlertRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        AcknowledgeAlertRequest req = request != null ? request : new AcknowledgeAlertRequest();
        SloAlertDto acked = sloService.acknowledgeAlert(alertId, req, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Alert acknowledged successfully", acked));
    }

    @PostMapping("/alerts/{alertId}/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canManageSloAlerts()")
    public ResponseEntity<ApiResponse<SloAlertDto>> resolveAlert(
            @PathVariable String alertId,
            @RequestBody(required = false) ResolveAlertRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String actorRole = getPrimaryRole(principal);
        ResolveAlertRequest req = request != null ? request : new ResolveAlertRequest();
        SloAlertDto resolved = sloService.resolveAlert(alertId, req, actor, actorRole);
        return ResponseEntity.ok(ApiResponse.success("Alert resolved successfully", resolved));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewSloDashboard()")
    public ResponseEntity<ApiResponse<List<SloAuditLedgerDto>>> getAuditLedger(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SloAuditLedgerDto> ledger = sloService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("SLO audit ledger retrieved successfully", ledger));
    }

    private String getPrimaryRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_USER";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }
}

