package com.hyrrapp.modules.eventbus;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 22 - Internal Event Bus and Integration Triggers REST API.
 *
 * Provides secured, user-scoped inspection of domain events, trigger execution
 * statuses, and event type catalog.
 */
@RestController
@RequestMapping("/api/v1/eventbus")
@RequiredArgsConstructor
public class EventBusController {

    private final EventBusService service;

    @GetMapping("/catalog")
    public ApiResponse<List<EventBusService.EventTypeCatalogEntry>> catalog() {
        return ApiResponse.success(service.catalog());
    }

    @GetMapping("/history")
    public ApiResponse<Page<EventBusService.EventHistoryEntry>> eventHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) EventType eventType,
            @RequestParam(required = false) OutboxStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.success(service.eventHistory(principal, eventType, status, page, size));
    }

    @GetMapping("/history/{eventId}")
    public ApiResponse<EventBusService.EventHistoryEntry> eventDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String eventId
    ) {
        return ApiResponse.success(service.getEventDetail(principal, eventId));
    }

    @GetMapping("/history/{eventId}/triggers")
    public ApiResponse<List<EventBusService.TriggerExecutionResult>> triggerResults(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String eventId
    ) {
        return ApiResponse.success(service.triggerResults(principal, eventId));
    }

    @GetMapping("/summary")
    public ApiResponse<EventBusService.TriggerSummary> summary(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.success(service.triggerSummary(principal));
    }
}
