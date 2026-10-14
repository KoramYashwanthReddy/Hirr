package com.hyrrapp.modules.integration.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.integration.analytics.dto.*;
import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;
import com.hyrrapp.modules.integration.analytics.service.IntegrationAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/integrations/analytics")
@RequiredArgsConstructor
public class IntegrationAnalyticsController {

    private final IntegrationAnalyticsService analyticsService;

    @GetMapping("/overview")
    public ApiResponse<AnalyticsOverviewResponse> getOverview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "DAILY") AnalyticsTimeInterval interval
    ) {
        requireAuth(principal);
        return ApiResponse.success(analyticsService.getOverview(principal, from, to, interval));
    }

    @GetMapping("/timeseries")
    public ApiResponse<TimeseriesAnalyticsResponse> getTimeseries(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "DAILY") AnalyticsTimeInterval interval
    ) {
        requireAuth(principal);
        return ApiResponse.success(analyticsService.getTimeseries(principal, from, to, interval));
    }

    @GetMapping("/webhooks")
    public ApiResponse<WebhookAnalyticsResponse> getWebhookAnalytics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) Long endpointId
    ) {
        requireAuth(principal);
        return ApiResponse.success(analyticsService.getWebhookAnalytics(principal, from, to, endpointId));
    }

    @GetMapping("/workflows")
    public ApiResponse<WorkflowAnalyticsResponse> getWorkflowAnalytics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) Long ruleId
    ) {
        requireAuth(principal);
        return ApiResponse.success(analyticsService.getWorkflowAnalytics(principal, from, to, ruleId));
    }

    @GetMapping("/eventbus")
    public ApiResponse<EventBusAnalyticsResponse> getEventBusAnalytics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) EventType eventType
    ) {
        requireAuth(principal);
        return ApiResponse.success(analyticsService.getEventBusAnalytics(principal, from, to, eventType));
    }

    @GetMapping("/providers")
    public ApiResponse<ProviderUsageAnalyticsResponse> getProviderUsage(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
    ) {
        requireAuth(principal);
        return ApiResponse.success(analyticsService.getProviderUsage(principal, from, to));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
    ) {
        requireAuth(principal);
        byte[] csvData = analyticsService.exportCsv(principal, from, to);
        String filename = "integration-analytics-" + System.currentTimeMillis() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user required for integration analytics");
        }
    }
}
