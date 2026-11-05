package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.capacity.model.*;
import com.hyrrapp.notification.capacity.service.AutoscalingPolicyCoordinator;
import com.hyrrapp.notification.capacity.service.CapacityPlanningService;
import com.hyrrapp.notification.capacity.service.DeliveryCostMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Module 49: Admin Controller for Capacity Planning, Delivery-Cost Monitoring, Autoscaling & Resource Optimization.
 * Exposes endpoints for calculating capacity models, queue drain times, FinOps delivery costs,
 * saturation triggers, autoscaling policy evaluations, and running synthetic benchmark simulations.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/capacity-cost", "/api/v1/admin/capacity-cost"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminCapacityAndCostController {

    private final CapacityPlanningService capacityPlanningService;
    private final DeliveryCostMonitoringService costMonitoringService;
    private final AutoscalingPolicyCoordinator autoscalingCoordinator;

    @GetMapping("/capacity-model")
    public ResponseEntity<ApiResponse<CapacityModelDto>> getCapacityModel() {
        var model = capacityPlanningService.calculateCapacityModel();
        return ResponseEntity.ok(ApiResponse.success("Capacity model evaluated successfully", model));
    }

    @GetMapping("/saturation-check")
    public ResponseEntity<ApiResponse<SaturationCheckResultDto>> checkSaturation() {
        var result = capacityPlanningService.checkCapacitySaturation();
        return ResponseEntity.ok(ApiResponse.success("Capacity saturation check completed", result));
    }

    @GetMapping("/cost-report")
    public ResponseEntity<ApiResponse<DeliveryCostSummaryDto>> getCostReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        var summary = costMonitoringService.calculateDeliveryCostSummary(from, to);
        return ResponseEntity.ok(ApiResponse.success("Delivery cost summary generated successfully", summary));
    }

    @GetMapping("/cost-anomaly")
    public ResponseEntity<ApiResponse<CostAnomalyReportDto>> checkCostAnomaly(
            @RequestParam(defaultValue = "1.50") double thresholdPer1000) {
        var anomaly = costMonitoringService.detectCostAnomalies(thresholdPer1000);
        return ResponseEntity.ok(ApiResponse.success("Cost anomaly evaluation completed", anomaly));
    }

    @GetMapping("/scaling-policy")
    public ResponseEntity<ApiResponse<AutoscalingPolicyDto>> getScalingPolicy() {
        var policy = autoscalingCoordinator.evaluateScalingPolicy();
        return ResponseEntity.ok(ApiResponse.success("Autoscaling policy evaluated successfully", policy));
    }

    @PostMapping("/benchmark-simulation")
    public ResponseEntity<ApiResponse<CapacityBenchmarkResultDto>> runBenchmark(
            @RequestParam(defaultValue = "8") int concurrency,
            @RequestParam(defaultValue = "200") int iterations) {
        var result = capacityPlanningService.runBenchmarkSimulation(concurrency, iterations);
        return ResponseEntity.ok(ApiResponse.success("Capacity benchmark simulation executed successfully", result));
    }
}

