package com.hyrrapp.search.analytics;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller exposing privacy-aware search analytics collection and feedback endpoints (Module 56).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/analytics")
@RequiredArgsConstructor
public class SearchAnalyticsController {

    private final SearchAnalyticsService analyticsService;

    @PostMapping("/event")
    public ResponseEntity<ApiResponse<Void>> recordEvent(
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestBody RecordSearchInteractionRequest request) {
        analyticsService.recordInteraction(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Search analytics event recorded", null));
    }

    @PostMapping("/feedback")
    public ResponseEntity<ApiResponse<SearchFeedback>> submitFeedback(
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestBody SubmitSearchFeedbackRequest request) {
        SearchFeedback feedback = analyticsService.submitFeedback(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Search quality feedback recorded successfully", feedback));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SearchAnalyticsSummaryReport>> getSummary(
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestParam(name = "tenantId", required = false) Long tenantId) {
        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(principal, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Tenant search analytics summary retrieved successfully", report));
    }

    @GetMapping("/platform-summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SearchAnalyticsSummaryReport>> getPlatformSummary(
            @AuthenticationPrincipal SearchPrincipal principal) {
        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(principal, null);
        return ResponseEntity.ok(ApiResponse.success("Platform search analytics summary retrieved successfully", report));
    }
}

