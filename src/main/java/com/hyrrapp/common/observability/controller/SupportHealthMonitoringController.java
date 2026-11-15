package com.hyrrapp.common.observability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.service.SupportAlertManagementService;
import com.hyrrapp.common.observability.service.SupportServiceHealthMonitoringService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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
 * Enterprise Service Health Monitoring, Metrics, Alerting & Operational Dashboards Controller (Module 107).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/health-monitoring")
@RequiredArgsConstructor
public class SupportHealthMonitoringController {

    private final SupportServiceHealthMonitoringService healthMonitoringService;
    private final SupportAlertManagementService alertManagementService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<OperationalHealthCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested operational health catalog",
                principal != null ? principal.getUsername() : "system");
        OperationalHealthCatalogDto catalog = healthMonitoringService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Operational health catalog retrieved successfully", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<OperationalDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        OperationalDashboardSummaryDto summary = healthMonitoringService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Operational dashboard summary retrieved", summary));
    }

    @GetMapping("/services")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<List<MonitoredServiceDto>>> getServices() {
        List<MonitoredServiceDto> services = healthMonitoringService.getAllMonitoredServices();
        return ResponseEntity.ok(ApiResponse.success("Monitored services retrieved", services));
    }

    @GetMapping("/services/{serviceId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<MonitoredServiceDto>> getService(
            @PathVariable String serviceId) {
        MonitoredServiceDto service = healthMonitoringService.getMonitoredService(serviceId);
        return ResponseEntity.ok(ApiResponse.success("Monitored service retrieved", service));
    }

    @PostMapping("/services/probe")
    @PreAuthorize("@supportSecurityEvaluator.canManageMonitoringConfig()")
    public ResponseEntity<ApiResponse<ServiceHealthProbeResultDto>> probeService(
            @RequestBody Map<String, String> body) {
        String serviceId = body.getOrDefault("serviceId", "hyrrapp-core");
        ServiceHealthProbeResultDto result = healthMonitoringService.probeService(serviceId);
        return ResponseEntity.ok(ApiResponse.success("Service health probe completed", result));
    }

    @PostMapping("/services")
    @PreAuthorize("@supportSecurityEvaluator.canManageMonitoringConfig()")
    public ResponseEntity<ApiResponse<MonitoredServiceDto>> registerService(
            @Valid @RequestBody RegisterMonitoredServiceRequest request) {
        MonitoredServiceDto service = healthMonitoringService.registerService(request);
        return ResponseEntity.ok(ApiResponse.success("Monitored service registered", service));
    }

    @GetMapping("/alerts")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<List<AlertOccurrenceDto>>> getAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity) {
        List<AlertOccurrenceDto> alerts = alertManagementService.getAlertOccurrences(status, severity);
        return ResponseEntity.ok(ApiResponse.success("Alert occurrences retrieved", alerts));
    }

    @GetMapping("/alerts/{alertId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<AlertOccurrenceDto>> getAlert(
            @PathVariable String alertId) {
        AlertOccurrenceDto alert = alertManagementService.getAlertOccurrence(alertId);
        return ResponseEntity.ok(ApiResponse.success("Alert occurrence retrieved", alert));
    }

    @PostMapping("/alerts/{alertId}/acknowledge")
    @PreAuthorize("@supportSecurityEvaluator.canManageAlerts()")
    public ResponseEntity<ApiResponse<AlertOccurrenceDto>> acknowledgeAlert(
            @PathVariable String alertId,
            @RequestBody(required = false) AcknowledgeAlertRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        AlertOccurrenceDto alert = alertManagementService.acknowledgeAlert(alertId, actor, request);
        return ResponseEntity.ok(ApiResponse.success("Alert acknowledged successfully", alert));
    }

    @PostMapping("/alerts/{alertId}/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canManageAlerts()")
    public ResponseEntity<ApiResponse<AlertOccurrenceDto>> resolveAlert(
            @PathVariable String alertId,
            @RequestBody(required = false) ResolveAlertRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        AlertOccurrenceDto alert = alertManagementService.resolveAlert(alertId, actor, request);
        return ResponseEntity.ok(ApiResponse.success("Alert resolved successfully", alert));
    }

    @PostMapping("/alerts/{alertId}/suppress")
    @PreAuthorize("@supportSecurityEvaluator.canManageAlerts()")
    public ResponseEntity<ApiResponse<AlertOccurrenceDto>> suppressAlert(
            @PathVariable String alertId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        String reason = body != null ? body.getOrDefault("reason", "Suppressed by operator") : "Suppressed by operator";
        AlertOccurrenceDto alert = alertManagementService.suppressAlert(alertId, actor, reason);
        return ResponseEntity.ok(ApiResponse.success("Alert suppressed successfully", alert));
    }

    @GetMapping("/alerts/{alertId}/events")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<List<AlertLifecycleEventDto>>> getAlertEvents(
            @PathVariable String alertId) {
        List<AlertLifecycleEventDto> events = alertManagementService.getAlertLifecycleEvents(alertId);
        return ResponseEntity.ok(ApiResponse.success("Alert lifecycle events retrieved", events));
    }

    @GetMapping("/rules")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<List<AlertRuleDto>>> getRules() {
        List<AlertRuleDto> rules = alertManagementService.getAllRules();
        return ResponseEntity.ok(ApiResponse.success("Alert rules retrieved", rules));
    }

    @GetMapping("/rules/{ruleId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewHealthDashboard()")
    public ResponseEntity<ApiResponse<AlertRuleDto>> getRule(
            @PathVariable String ruleId) {
        AlertRuleDto rule = alertManagementService.getRule(ruleId);
        return ResponseEntity.ok(ApiResponse.success("Alert rule retrieved", rule));
    }

    @PostMapping("/rules")
    @PreAuthorize("@supportSecurityEvaluator.canManageAlertRules()")
    public ResponseEntity<ApiResponse<AlertRuleDto>> createRule(
            @Valid @RequestBody CreateAlertRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        AlertRuleDto rule = alertManagementService.createRule(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Alert rule created successfully", rule));
    }

    @PutMapping("/rules/{ruleId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAlertRules()")
    public ResponseEntity<ApiResponse<AlertRuleDto>> updateRule(
            @PathVariable String ruleId,
            @Valid @RequestBody UpdateAlertRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        AlertRuleDto rule = alertManagementService.updateRule(ruleId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Alert rule updated successfully", rule));
    }

    @PostMapping("/rules/{ruleId}/evaluate")
    @PreAuthorize("@supportSecurityEvaluator.canManageAlerts()")
    public ResponseEntity<ApiResponse<AlertOccurrenceDto>> evaluateRule(
            @PathVariable String ruleId,
            @RequestBody Map<String, Double> body) {
        Double metricValue = body.getOrDefault("metricValue", 0.0);
        AlertOccurrenceDto occurrence = alertManagementService.evaluateRule(ruleId, metricValue);
        return ResponseEntity.ok(ApiResponse.success("Rule evaluation completed", occurrence));
    }
}

