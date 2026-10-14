package com.hyrrapp.modules.integration.alerts.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.dto.*;
import com.hyrrapp.modules.integration.alerts.service.IntegrationAlertEvaluationService;
import com.hyrrapp.modules.integration.alerts.service.IntegrationAlertService;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/alerts")
@RequiredArgsConstructor
public class IntegrationAlertController {

    private final IntegrationAlertService alertService;
    private final IntegrationAlertEvaluationService evaluationService;

    @GetMapping("/metrics")
    public ApiResponse<AlertSummaryMetricsResponse> getSummaryMetrics(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.getSummaryMetrics(principal));
    }

    @GetMapping
    public ApiResponse<Page<AlertIncidentDto>> searchIncidents(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) AlertSeverity severity,
            @RequestParam(required = false) String componentType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        requireAuth(principal);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 100));
        return ApiResponse.success(alertService.searchIncidents(
                principal, status, severity, componentType, from, to, PageRequest.of(boundedPage, boundedSize)
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<AlertIncidentDetailResponse> getIncidentDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.getIncidentDetail(principal, id));
    }

    @PostMapping("/{id}/acknowledge")
    public ApiResponse<AlertIncidentDto> acknowledgeAlert(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) @Valid AcknowledgeAlertRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.acknowledgeAlert(principal, id, request));
    }

    @PostMapping("/{id}/resolve")
    public ApiResponse<AlertIncidentDto> resolveAlert(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) @Valid ResolveAlertRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.resolveAlert(principal, id, request));
    }

    @GetMapping("/rules")
    public ApiResponse<List<AlertRuleDto>> getRules(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.getRules(principal));
    }

    @PostMapping("/rules")
    public ApiResponse<AlertRuleDto> createRule(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody @Valid CreateAlertRuleRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.createRule(principal, request));
    }

    @PutMapping("/rules/{ruleId}")
    public ApiResponse<AlertRuleDto> updateRule(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long ruleId,
            @RequestBody @Valid UpdateAlertRuleRequest request
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.updateRule(principal, ruleId, request));
    }

    @PatchMapping("/rules/{ruleId}/toggle")
    public ApiResponse<AlertRuleDto> toggleRule(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long ruleId
    ) {
        requireAuth(principal);
        return ApiResponse.success(alertService.toggleRule(principal, ruleId));
    }

    @DeleteMapping("/rules/{ruleId}")
    public ApiResponse<Void> deleteRule(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long ruleId
    ) {
        requireAuth(principal);
        alertService.deleteRule(principal, ruleId);
        return ApiResponse.success(null);
    }

    @PostMapping("/evaluate")
    public ApiResponse<AlertEvaluationResultDto> triggerEvaluation(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return ApiResponse.success(evaluationService.evaluateForUser(principal));
    }

    @GetMapping("/notifications")
    public ApiResponse<Page<AlertNotificationLogDto>> getNotificationLogs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        requireAuth(principal);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 100));
        return ApiResponse.success(alertService.getNotificationLogs(principal, PageRequest.of(boundedPage, boundedSize)));
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user required for integration alerts");
        }
    }
}
