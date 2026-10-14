package com.hyrrapp.modules.integration.health.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.health.dto.*;
import com.hyrrapp.modules.integration.health.service.IntegrationHealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/health")
@RequiredArgsConstructor
public class IntegrationHealthController {

    private final IntegrationHealthService healthService;

    @GetMapping("/summary")
    public ApiResponse<IntegrationHealthDashboardResponse> getSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1440") int windowMinutes
    ) {
        return ApiResponse.success(healthService.getDashboard(principal, windowMinutes));
    }

    @GetMapping("/instances/{id}")
    public ApiResponse<InstanceHealthDetailResponse> getInstanceHealth(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "1440") int windowMinutes
    ) {
        return ApiResponse.success(healthService.getInstanceHealth(principal, id, windowMinutes));
    }

    @PostMapping("/instances/{id}/check")
    public ApiResponse<InstanceHealthDetailResponse> checkInstanceHealth(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return ApiResponse.success("Health check completed", healthService.checkInstanceHealth(principal, id));
    }

    @GetMapping("/webhooks/{id}")
    public ApiResponse<WebhookHealthDetailResponse> getWebhookHealth(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "1440") int windowMinutes
    ) {
        return ApiResponse.success(healthService.getWebhookHealth(principal, id, windowMinutes));
    }

    @GetMapping("/workflows")
    public ApiResponse<WorkflowHealthDetailResponse> getWorkflowHealth(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1440") int windowMinutes
    ) {
        return ApiResponse.success(healthService.getWorkflowHealth(principal, windowMinutes));
    }

    @GetMapping("/eventbus")
    public ApiResponse<EventBusHealthDetailResponse> getEventBusHealth(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1440") int windowMinutes
    ) {
        return ApiResponse.success(healthService.getEventBusHealth(principal, windowMinutes));
    }

    @GetMapping("/alerts")
    public ApiResponse<List<IntegrationHealthAlertDto>> getAlerts(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.success(healthService.getAlerts(principal));
    }

    @PostMapping("/alerts/{alertId}/ack")
    public ApiResponse<IntegrationHealthAlertDto> acknowledgeAlert(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String alertId,
            @RequestBody(required = false) AcknowledgeAlertRequest request
    ) {
        return ApiResponse.success("Alert acknowledged", healthService.acknowledgeAlert(principal, alertId, request));
    }
}
