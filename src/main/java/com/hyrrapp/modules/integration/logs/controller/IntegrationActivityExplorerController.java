package com.hyrrapp.modules.integration.logs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.logs.dto.*;
import com.hyrrapp.modules.integration.logs.model.ActivityCategory;
import com.hyrrapp.modules.integration.logs.model.ActivityOutcome;
import com.hyrrapp.modules.integration.logs.service.IntegrationActivityExplorerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/integrations/logs")
@RequiredArgsConstructor
public class IntegrationActivityExplorerController {

    private final IntegrationActivityExplorerService explorerService;

    @GetMapping("/activities")
    public ApiResponse<Page<UnifiedActivityItemDto>> searchActivities(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) ActivityCategory category,
            @RequestParam(required = false) ActivityOutcome outcome,
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        requireAuth(principal);
        int boundedSize = Math.max(1, Math.min(size, 100));
        int boundedPage = Math.max(0, page);
        return ApiResponse.success(explorerService.searchActivities(
                principal, from, to, category, outcome, eventId, query, PageRequest.of(boundedPage, boundedSize)
        ));
    }

    @GetMapping("/activities/{activityId}")
    public ApiResponse<UnifiedActivityDetailResponse> getActivityDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String activityId
    ) {
        requireAuth(principal);
        return ApiResponse.success(explorerService.getActivityDetail(principal, activityId));
    }

    @GetMapping("/trace/{eventId}")
    public ApiResponse<IntegrationTraceGraphResponse> getTraceGraph(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String eventId
    ) {
        requireAuth(principal);
        return ApiResponse.success(explorerService.getTraceGraph(principal, eventId));
    }

    @GetMapping("/filters")
    public ApiResponse<ActivityFilterOptionsDto> getFilterOptions(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return ApiResponse.success(explorerService.getFilterOptions(principal));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(required = false) ActivityCategory category,
            @RequestParam(required = false) ActivityOutcome outcome,
            @RequestParam(required = false) String eventId,
            @RequestParam(required = false) String query
    ) {
        requireAuth(principal);
        byte[] csvData = explorerService.exportCsv(principal, from, to, category, outcome, eventId, query);
        String filename = "integration-activities-" + System.currentTimeMillis() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user required for integration activity explorer");
        }
    }
}
