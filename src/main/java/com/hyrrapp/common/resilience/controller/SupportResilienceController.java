package com.hyrrapp.common.resilience.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.resilience.dto.*;
import com.hyrrapp.common.resilience.service.SupportResilienceManagementService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise Resilience Patterns, Timeouts, Circuit Breakers & Failure Isolation Controller (Module 108).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/resilience")
@RequiredArgsConstructor
public class SupportResilienceController {

    private final SupportResilienceManagementService resilienceService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<ResilienceCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested resilience catalog",
                principal != null ? principal.getUsername() : "system");
        ResilienceCatalogDto catalog = resilienceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Resilience architecture catalog retrieved", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<ResilienceDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        ResilienceDashboardSummaryDto summary = resilienceService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Resilience dashboard summary retrieved", summary));
    }

    @GetMapping("/circuits")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<List<CircuitBreakerStatusDto>>> getCircuits() {
        List<CircuitBreakerStatusDto> circuits = resilienceService.getAllCircuitStates();
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker statuses retrieved", circuits));
    }

    @GetMapping("/circuits/{dependencyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<CircuitBreakerStatusDto>> getCircuit(
            @PathVariable String dependencyId) {
        CircuitBreakerStatusDto circuit = resilienceService.getCircuitState(dependencyId);
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker status retrieved", circuit));
    }

    @PostMapping("/circuits/{dependencyId}/trip")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteResilienceOperations()")
    public ResponseEntity<ApiResponse<CircuitBreakerStatusDto>> tripCircuit(
            @PathVariable String dependencyId,
            @RequestBody(required = false) CircuitTripRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        CircuitBreakerStatusDto status = resilienceService.tripCircuit(dependencyId, actor, request);
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker manually tripped to OPEN", status));
    }

    @PostMapping("/circuits/{dependencyId}/reset")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteResilienceOperations()")
    public ResponseEntity<ApiResponse<CircuitBreakerStatusDto>> resetCircuit(
            @PathVariable String dependencyId,
            @RequestBody(required = false) CircuitResetRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        CircuitBreakerStatusDto status = resilienceService.resetCircuit(dependencyId, actor, request);
        return ResponseEntity.ok(ApiResponse.success("Circuit breaker reset to CLOSED", status));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<List<ResiliencePolicyDto>>> getPolicies() {
        List<ResiliencePolicyDto> policies = resilienceService.getAllPolicies();
        return ResponseEntity.ok(ApiResponse.success("Resilience policies retrieved", policies));
    }

    @GetMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<ResiliencePolicyDto>> getPolicy(
            @PathVariable String policyId) {
        ResiliencePolicyDto policy = resilienceService.getPolicy(policyId);
        return ResponseEntity.ok(ApiResponse.success("Resilience policy retrieved", policy));
    }

    @PostMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canManageResiliencePolicies()")
    public ResponseEntity<ApiResponse<ResiliencePolicyDto>> createPolicy(
            @Valid @RequestBody CreateResiliencePolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        ResiliencePolicyDto policy = resilienceService.createPolicy(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Resilience policy created successfully", policy));
    }

    @PutMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageResiliencePolicies()")
    public ResponseEntity<ApiResponse<ResiliencePolicyDto>> updatePolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateResiliencePolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        ResiliencePolicyDto policy = resilienceService.updatePolicy(policyId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Resilience policy updated successfully", policy));
    }

    @GetMapping("/events")
    @PreAuthorize("@supportSecurityEvaluator.canViewResilienceDashboard()")
    public ResponseEntity<ApiResponse<List<ResilienceEventDto>>> getEvents(
            @RequestParam(required = false) String dependencyId) {
        List<ResilienceEventDto> events = resilienceService.getRecentEvents(dependencyId);
        return ResponseEntity.ok(ApiResponse.success("Resilience lifecycle events retrieved", events));
    }

    @PostMapping("/policies/{policyId}/simulate")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteResilienceOperations()")
    public ResponseEntity<ApiResponse<SimulateResilienceResponse>> simulate(
            @PathVariable String policyId,
            @RequestBody SimulateResilienceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        SimulateResilienceResponse response = resilienceService.simulateExecution(policyId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Resilience execution simulation completed", response));
    }
}

