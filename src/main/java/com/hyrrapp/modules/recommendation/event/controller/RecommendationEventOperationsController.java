package com.hyrrapp.modules.recommendation.event.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventMetricsDto;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventProcessingResult;
import com.hyrrapp.modules.recommendation.event.dto.TriggerRecommendationRefreshRequest;
import com.hyrrapp.modules.recommendation.event.service.RecommendationEventUpdateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * REST API Controller for Module 27: Event-Driven Recommendation Updates & Operational Observability.
 * Provides manual refresh triggers, operational event metrics, and administrative event simulations.
 */
@RestController
@RequestMapping("/api/v1/recommendations/events")
@RequiredArgsConstructor
@Slf4j
public class RecommendationEventOperationsController {

    private final RecommendationEventUpdateService eventUpdateService;

    @PostMapping("/refresh")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationEventProcessingResult>> triggerRefresh(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) TriggerRecommendationRefreshRequest request
    ) {
        if (request == null) {
            request = new TriggerRecommendationRefreshRequest();
        }

        // Horizontal authorization enforcement: regular users cannot force refresh on behalf of another user
        boolean isAdmin = principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN;
        if (!isAdmin || request.getUserId() == null) {
            request.setUserId(principal.getId());
        }

        RecommendationEventProcessingResult result = eventUpdateService.triggerManualRefresh(request);
        return ResponseEntity.ok(ApiResponse.success("Recommendation refresh triggered successfully", result));
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationEventMetricsDto>> getMetrics() {
        RecommendationEventMetricsDto metrics = eventUpdateService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Operational event metrics retrieved successfully", metrics));
    }

    @PostMapping("/simulate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationEventProcessingResult>> simulateEvent(
            @RequestParam EventType eventType,
            @RequestParam(required = false) Long aggregateId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId
    ) {
        DomainEvent simEvent = DomainEvent.builder()
                .eventId("sim-" + UUID.randomUUID())
                .eventType(eventType)
                .aggregateType(eventType.name().startsWith("JOB") ? "JOB_POSTING" : "USER")
                .aggregateId(aggregateId != null ? aggregateId : (jobId != null ? jobId : 100L))
                .userId(userId)
                .payload(Map.of(
                        "companyId", companyId != null ? companyId : 10L,
                        "jobId", jobId != null ? jobId : 100L
                ))
                .build();

        RecommendationEventProcessingResult result = eventUpdateService.processDomainEvent(simEvent);
        return ResponseEntity.ok(ApiResponse.success("Domain event simulation completed successfully", result));
    }
}
