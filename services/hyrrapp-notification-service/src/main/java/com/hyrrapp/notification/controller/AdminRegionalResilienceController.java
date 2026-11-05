package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.recovery.region.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Module 48: Admin Controller for Regional Resilience, Cross-Region Failover & Disaster Recovery.
 * Exposes endpoints for inspecting regional role/status, executing pre-flight health gates,
 * initiating dry-run simulations, triggering writer fencing, executing orchestrated failover/failback,
 * and reviewing verified RTO/RPO posture.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/regional-resilience", "/api/v1/admin/regional-resilience"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminRegionalResilienceController {

    private final RegionalResilienceCoordinator regionalCoordinator;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<RegionalStatusDto>> getRegionalStatus() {
        var status = regionalCoordinator.getRegionalStatus();
        return ResponseEntity.ok(ApiResponse.success("Regional resilience status retrieved successfully", status));
    }

    @GetMapping("/preflight")
    public ResponseEntity<ApiResponse<FailoverPreflightCheckDto>> executePreflightCheck(
            @RequestParam(defaultValue = "us-west-2") String targetRegionId) {
        var preflight = regionalCoordinator.executePreflightCheck(targetRegionId);
        return ResponseEntity.ok(ApiResponse.success("Failover preflight check completed", preflight));
    }

    @PostMapping("/failover")
    public ResponseEntity<ApiResponse<RegionalFailoverResultDto>> executeFailover(
            @RequestBody RegionalFailoverCommand command) {
        var result = regionalCoordinator.executeFailover(command);
        return ResponseEntity.ok(ApiResponse.success("Regional failover completed", result));
    }

    @PostMapping("/failback")
    public ResponseEntity<ApiResponse<RegionalFailoverResultDto>> executeFailback(
            @RequestBody RegionalFailoverCommand command) {
        var result = regionalCoordinator.executeFailback(command);
        return ResponseEntity.ok(ApiResponse.success("Regional failback completed", result));
    }

    @PostMapping("/fence")
    public ResponseEntity<ApiResponse<RegionalFailoverResultDto>> fenceRegion(
            @RequestBody FencingCommand command) {
        var result = regionalCoordinator.fenceRegion(command);
        return ResponseEntity.ok(ApiResponse.success("Regional writer fencing updated", result));
    }

    @PostMapping("/simulate-dry-run")
    public ResponseEntity<ApiResponse<RegionalFailoverResultDto>> simulateDryRun(
            @RequestBody RegionalFailoverCommand command) {
        // Force dryRun=true for this simulation endpoint
        var dryRunCommand = new RegionalFailoverCommand(
                command.sourceRegionId(),
                command.targetRegionId(),
                command.operator(),
                command.reason(),
                true, // dryRun forced
                command.forceUncleanFailover()
        );
        var result = regionalCoordinator.executeFailover(dryRunCommand);
        return ResponseEntity.ok(ApiResponse.success("Regional failover dry-run simulation completed", result));
    }

    @GetMapping("/rto-rpo")
    public ResponseEntity<ApiResponse<RtoRpoAssessmentDto>> getRtoRpoAssessment() {
        var assessment = regionalCoordinator.getRtoRpoAssessment();
        return ResponseEntity.ok(ApiResponse.success("RTO and RPO assessment retrieved successfully", assessment));
    }
}

