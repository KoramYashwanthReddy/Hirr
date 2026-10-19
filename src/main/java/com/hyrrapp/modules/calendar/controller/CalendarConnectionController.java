package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.calendar.service.CalendarOAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStatus;

@RestController
@RequestMapping({"/api/v1/calendar", "/api/calendar"})
@RequiredArgsConstructor
public class CalendarConnectionController {

    private final CalendarIntegrationService calendarIntegrationService;
    private final CalendarOAuthService calendarOAuthService;
    private final com.hyrrapp.modules.calendar.service.CalendarConflictReconciliationService conflictReconciliationService;

    @GetMapping("/connections")
    public ResponseEntity<ApiResponse<List<CalendarConnectionResponse>>> getConnections(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarConnectionResponse> responses = calendarIntegrationService.getConnections(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar connections retrieved successfully", responses));
    }

    @DeleteMapping("/connections/{id}")
    public ResponseEntity<ApiResponse<Void>> disconnect(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        calendarIntegrationService.disconnect(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar connection disconnected successfully", null));
    }

    @GetMapping("/connections/{id}/calendars")
    public ResponseEntity<ApiResponse<List<CalendarInfoResponse>>> listCalendars(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarInfoResponse> responses = calendarIntegrationService.listCalendars(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Available calendars retrieved successfully", responses));
    }

    @PostMapping("/connections/{id}/select-calendar")
    public ResponseEntity<ApiResponse<CalendarConnectionResponse>> selectCalendar(
            @PathVariable Long id,
            @Valid @RequestBody SelectCalendarRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarConnectionResponse response = calendarIntegrationService.selectCalendar(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar selected successfully", response));
    }

    @PutMapping("/connections/{id}/settings")
    public ResponseEntity<ApiResponse<CalendarConnectionResponse>> updateSettings(
            @PathVariable Long id,
            @RequestBody UpdateConnectionSettingsRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarConnectionResponse response = calendarIntegrationService.updateConnectionSettings(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Connection settings updated successfully", response));
    }

    @PostMapping("/connections/{id}/sync")
    public ResponseEntity<ApiResponse<CalendarSyncHistoryDto>> triggerSync(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncHistoryDto history = calendarIntegrationService.triggerSync(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar sync executed successfully", history));
    }

    @GetMapping("/connections/{id}/history")
    public ResponseEntity<ApiResponse<List<CalendarSyncHistoryDto>>> getSyncHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarSyncHistoryDto> history = calendarIntegrationService.getSyncHistory(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Sync history retrieved successfully", history));
    }

    @GetMapping("/sync/history")
    public ResponseEntity<ApiResponse<List<CalendarSyncHistoryDto>>> getUserSyncHistory(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarSyncHistoryDto> history = calendarIntegrationService.getUserSyncHistory(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User sync history retrieved successfully", history));
    }

    @PostMapping("/sync/retry-failed")
    public ResponseEntity<ApiResponse<RetryFailedSyncResponse>> retryFailedSyncs(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        RetryFailedSyncResponse response = calendarIntegrationService.retryFailedSyncs(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Retry operations completed", response));
    }

    @GetMapping("/conflicts")
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<CalendarSyncConflictDto>>> listConflicts(
            @RequestParam(required = false) ConflictResolutionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        org.springframework.data.domain.Page<CalendarSyncConflictDto> conflicts = conflictReconciliationService.listConflicts(
                userDetails.getUsername(), status, org.springframework.data.domain.PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Calendar conflicts retrieved successfully", conflicts));
    }

    @GetMapping("/conflicts/summary")
    public ResponseEntity<ApiResponse<ConflictSummaryDto>> getConflictSummary(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        ConflictSummaryDto summary = conflictReconciliationService.getConflictSummary(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conflict summary retrieved successfully", summary));
    }

    @GetMapping("/conflicts/{id}")
    public ResponseEntity<ApiResponse<CalendarSyncConflictDto>> getConflict(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncConflictDto conflict = conflictReconciliationService.getConflict(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conflict details retrieved successfully", conflict));
    }

    @PostMapping("/conflicts/{id}/resolve")
    public ResponseEntity<ApiResponse<CalendarSyncConflictDto>> resolveConflict(
            @PathVariable Long id,
            @Valid @RequestBody ResolveConflictRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncConflictDto resolved = conflictReconciliationService.resolveConflict(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conflict resolved successfully", resolved));
    }

    @PostMapping("/events/{id}/sync")
    public ResponseEntity<ApiResponse<CalendarSyncResponse>> syncEvent(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncResponse response = calendarIntegrationService.syncEvent(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event sync completed", response));
    }

    @GetMapping("/events/{id}/sync-status")
    public ResponseEntity<ApiResponse<CalendarSyncResponse>> getEventSyncStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncResponse response = calendarIntegrationService.getEventSyncStatus(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar event sync status retrieved", response));
    }

    @GetMapping("/events/{id}/ics")
    public ResponseEntity<String> exportEventIcs(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        String icsContent = calendarIntegrationService.generateEventIcs(id, userDetails.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"event-" + id + ".ics\"")
                .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                .body(icsContent);
    }

    @GetMapping("/{provider}/connect")
    public ResponseEntity<ApiResponse<OAuthConnectResponse>> initiateConnect(
            @PathVariable CalendarProvider provider,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        OAuthConnectResponse response = calendarOAuthService.initiateOAuth(provider, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("OAuth authorization URL generated", response));
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<ApiResponse<CalendarConnectionResponse>> handleCallback(
            @PathVariable CalendarProvider provider,
            @RequestParam String code,
            @RequestParam String state
    ) {
        CalendarConnectionResponse response = calendarOAuthService.handleCallback(provider, code, state);
        return ResponseEntity.ok(ApiResponse.success("Calendar provider connected successfully", response));
    }

    @PostMapping("/webhooks/{provider}")
    public ResponseEntity<?> handleWebhook(
            @PathVariable String provider,
            @RequestBody(required = false) String payload,
            @RequestHeader(required = false) Map<String, String> headers,
            @RequestParam(required = false) String validationToken
    ) {
        if (validationToken != null && !validationToken.isBlank()) {
            return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(validationToken);
        }
        CalendarProvider calProvider = CalendarProvider.valueOf(provider.toUpperCase());
        calendarIntegrationService.handleInboundWebhook(calProvider, payload, headers != null ? headers : Map.of());
        return ResponseEntity.ok("Webhook processed successfully");
    }
}
