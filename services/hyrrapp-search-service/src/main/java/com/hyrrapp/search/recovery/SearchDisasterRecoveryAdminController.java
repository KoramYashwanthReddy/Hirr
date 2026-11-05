package com.hyrrapp.search.recovery;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.security.SearchPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Privileged administrative controller for HUSP search backup, disaster recovery,
 * consistency verification, and business continuity operations (Module 52).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/recovery")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchDisasterRecoveryAdminController {

    private final SearchDisasterRecoveryService recoveryService;

    /**
     * Scope G: Pre-flight dependency audit across PostgreSQL, OpenSearch, Redis, and Tombstones.
     */
    @GetMapping("/preflight")
    public ResponseEntity<ApiResponse<SearchRecoveryPreflightReport>> getPreflightReport(
            @RequestParam(value = "family", required = false) String family) {

        IndexFamily resolved = (family != null && !family.isBlank()) ? IndexFamily.fromCode(family) : null;
        SearchRecoveryPreflightReport report = recoveryService.evaluatePreflight(resolved);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery preflight report generated", report));
    }

    /**
     * Scope A & F: Initializes a structured disaster recovery plan.
     */
    @PostMapping("/plan")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> createPlan(
            @Valid @RequestBody CreateRecoveryPlanRequest request,
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received recovery plan creation request from actor={}: {}", actor, request);
        SearchRecoveryPlan plan = recoveryService.createPlan(request, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Search disaster recovery plan created", plan));
    }

    /**
     * Scope D: Reconstructs clean search index from authoritative PostgreSQL projections.
     */
    @PostMapping("/reconstruct")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> reconstructIndex(
            @RequestParam("recoveryId") String recoveryId,
            @RequestParam(value = "batchSize", defaultValue = "100") int batchSize,
            @RequestParam(value = "maxRecords", required = false) Long maxRecords,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received index reconstruction request for recovery [{}] from actor={}", recoveryId, actor);
        SearchRecoveryPlan plan = recoveryService.executeReconstruction(recoveryId, batchSize, maxRecords);
        return ResponseEntity.ok(ApiResponse.success("Search index reconstruction executed", plan));
    }

    /**
     * Scope F: Validates source-to-index consistency and evaluates pre-cutover gate.
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> verifyConsistency(
            @RequestParam("recoveryId") String recoveryId,
            @RequestParam(value = "maxDiscrepancyPercentage", defaultValue = "0.0") double maxDiscrepancyPercentage,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received consistency verification request for recovery [{}] from actor={}", recoveryId, actor);
        SearchRecoveryPlan plan = recoveryService.verifyConsistency(recoveryId, maxDiscrepancyPercentage);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery consistency verified", plan));
    }

    /**
     * Scope E & G: Activates verified recovered index via atomic alias cutover and purges caches.
     */
    @PostMapping("/cutover")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> executeCutover(
            @RequestParam("recoveryId") String recoveryId,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received recovery cutover request for recovery [{}] from actor={}", recoveryId, actor);
        SearchRecoveryPlan plan = recoveryService.executeCutover(recoveryId);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery cutover completed successfully", plan));
    }

    /**
     * Scope J: Reverts recovery alias back to previous index and clears caches.
     */
    @PostMapping("/rollback")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> executeRollback(
            @RequestParam("recoveryId") String recoveryId,
            @RequestParam(value = "reason", defaultValue = "Operator requested rollback") String reason,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.warn("Received recovery rollback request for recovery [{}] from actor={}: reason={}", recoveryId, actor, reason);
        SearchRecoveryPlan plan = recoveryService.executeRollback(recoveryId, reason);
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery rollback executed", plan));
    }

    /**
     * Scope L: Executes automated end-to-end disaster recovery pipeline.
     */
    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> executeEndToEnd(
            @Valid @RequestBody ExecuteRecoveryRequest request,
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {

        String actor = resolveActor(principal);
        log.info("Received end-to-end recovery execution request from actor={}: {}", actor, request);
        SearchRecoveryPlan plan = recoveryService.executeEndToEnd(request, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("End-to-end disaster recovery executed", plan));
    }

    /**
     * Retrieves telemetry and status of a recovery plan.
     */
    @GetMapping("/status/{recoveryId}")
    public ResponseEntity<ApiResponse<SearchRecoveryPlan>> getStatus(@PathVariable("recoveryId") String recoveryId) {
        SearchRecoveryPlan plan = recoveryService.getPlan(recoveryId);
        return ResponseEntity.ok(ApiResponse.success("Recovery plan retrieved", plan));
    }

    /**
     * Lists all registered recovery plans.
     */
    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<SearchRecoveryPlan>>> getAllPlans() {
        List<SearchRecoveryPlan> plans = recoveryService.getAllPlans();
        return ResponseEntity.ok(ApiResponse.success("All disaster recovery plans retrieved", plans));
    }

    /**
     * Scope J: Toggles degraded business continuity search mode.
     */
    @PostMapping("/continuity/toggle")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleContinuityMode(
            @RequestParam("active") boolean active,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.warn("Business continuity mode toggled to [{}] by actor={}", active, actor);
        boolean state = recoveryService.setBusinessContinuityMode(active);
        return ResponseEntity.ok(ApiResponse.success("Business continuity mode updated",
                Map.of("active", state, "toggledBy", actor)));
    }

    /**
     * Checks current business continuity mode status.
     */
    @GetMapping("/continuity")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getContinuityStatus() {
        boolean active = recoveryService.isBusinessContinuityModeActive();
        return ResponseEntity.ok(ApiResponse.success("Business continuity status retrieved",
                Map.of("businessContinuityModeActive", active)));
    }

    private String resolveActor(SearchPrincipal principal) {
        if (principal != null) {
            if (principal.getEmail() != null && !principal.getEmail().isBlank()) {
                return principal.getEmail();
            }
            if (principal.getId() != null) {
                return "user-" + principal.getId();
            }
        }
        return "admin";
    }
}

