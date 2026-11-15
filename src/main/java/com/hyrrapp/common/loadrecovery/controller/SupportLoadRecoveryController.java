package com.hyrrapp.common.loadrecovery.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.loadrecovery.dto.*;
import com.hyrrapp.common.loadrecovery.service.SupportLoadRecoveryService;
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
 * Enterprise Load Testing, Chaos Injection & Disaster Recovery Controller (Module 119).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/load-recovery")
@CrossOrigin(origins = "*", allowedHeaders = "*")
@RequiredArgsConstructor
public class SupportLoadRecoveryController {

    private final SupportLoadRecoveryService loadRecoveryService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<LoadRecoveryCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested load recovery architecture catalog",
                principal != null ? principal.getUsername() : "system");
        LoadRecoveryCatalogDto catalog = loadRecoveryService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Load recovery catalog loaded", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<LoadRecoverySummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested load recovery dashboard summary",
                principal != null ? principal.getUsername() : "system");
        LoadRecoverySummaryDto summary = loadRecoveryService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Load recovery dashboard summary loaded", summary));
    }

    @GetMapping("/experiments")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<LoadExperimentDto>>> getAllExperiments(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested all load experiments",
                principal != null ? principal.getUsername() : "system");
        List<LoadExperimentDto> experiments = loadRecoveryService.getAllExperiments();
        return ResponseEntity.ok(ApiResponse.success("Load experiments retrieved", experiments));
    }

    @GetMapping("/experiments/{experimentId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<LoadExperimentDto>> getExperiment(
            @PathVariable String experimentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested load experiment: {}",
                principal != null ? principal.getUsername() : "system", experimentId);
        LoadExperimentDto experiment = loadRecoveryService.getExperiment(experimentId);
        return ResponseEntity.ok(ApiResponse.success("Load experiment retrieved", experiment));
    }

    @PostMapping("/experiments/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteLoadRecoveryExperiments()")
    public ResponseEntity<ApiResponse<LoadExperimentDto>> triggerExperiment(
            @RequestBody(required = false) TriggerLoadExperimentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "principal-sre";
        log.info("User [{}] triggered load experiment: profile={}, users={}",
                actor, request != null ? request.getWorkloadProfile() : "PROFILE_B_EXPECTED",
                request != null ? request.getVirtualUsers() : 100);
        LoadExperimentDto experiment = loadRecoveryService.triggerLoadExperiment(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Load experiment executed successfully", experiment));
    }

    @GetMapping("/chaos/injections")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<ChaosInjectionDto>>> getAllChaosInjections(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested chaos injections list",
                principal != null ? principal.getUsername() : "system");
        List<ChaosInjectionDto> injections = loadRecoveryService.getAllChaosInjections();
        return ResponseEntity.ok(ApiResponse.success("Chaos injections retrieved", injections));
    }

    @PostMapping("/chaos/inject")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteLoadRecoveryExperiments()")
    public ResponseEntity<ApiResponse<ChaosInjectionDto>> injectChaos(
            @RequestBody(required = false) TriggerChaosInjectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "principal-sre";
        log.info("User [{}] injected chaos: target={}, failureType={}",
                actor, request != null ? request.getTargetComponent() : "NOTIFICATION_BROKER",
                request != null ? request.getFailureType() : "OUTAGE_SIMULATION");
        ChaosInjectionDto injection = loadRecoveryService.injectChaos(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Chaos injection executed safely", injection));
    }

    @GetMapping("/dr/drills")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<DisasterRecoveryDrillDto>>> getAllDrills(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested disaster recovery drills",
                principal != null ? principal.getUsername() : "system");
        List<DisasterRecoveryDrillDto> drills = loadRecoveryService.getAllDrills();
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery drills retrieved", drills));
    }

    @PostMapping("/dr/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteLoadRecoveryExperiments()")
    public ResponseEntity<ApiResponse<DisasterRecoveryDrillDto>> triggerDrill(
            @RequestBody(required = false) TriggerDisasterRecoveryDrillRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "principal-sre";
        log.info("User [{}] triggered DR drill: drillType={}",
                actor, request != null ? request.getDrillType() : "POSTGRESQL_BACKUP_RESTORE");
        DisasterRecoveryDrillDto drill = loadRecoveryService.triggerDrill(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Disaster recovery drill executed successfully", drill));
    }

    @GetMapping("/profiles/scorecards")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<WorkloadProfileScorecardDto>>> getProfileScorecards(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested workload profile scorecards",
                principal != null ? principal.getUsername() : "system");
        List<WorkloadProfileScorecardDto> scorecards = loadRecoveryService.getProfileScorecards();
        return ResponseEntity.ok(ApiResponse.success("Workload profile scorecards retrieved", scorecards));
    }

    @GetMapping("/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewLoadRecoveryDashboard()")
    public ResponseEntity<ApiResponse<List<LoadDrillAuditDto>>> getAuditEvents(
            @RequestParam(required = false) String experimentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested load drill audit events for experiment: {}",
                principal != null ? principal.getUsername() : "system", experimentId);
        List<LoadDrillAuditDto> events = (experimentId != null && !experimentId.isBlank() && !"ALL".equalsIgnoreCase(experimentId.trim()))
                ? loadRecoveryService.getAuditEvents(experimentId.trim())
                : loadRecoveryService.getAllAuditEvents();
        return ResponseEntity.ok(ApiResponse.success("Load and drill audit trail retrieved", events));
    }
}

