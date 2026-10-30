package com.hyrrapp.modules.candidate.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.analytics.dto.*;
import com.hyrrapp.modules.candidate.analytics.service.CandidateCareerAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates/analytics")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class CandidateCareerAnalyticsController {

    private final CandidateCareerAnalyticsService analyticsService;
    private final UserRepository userRepository;

    private Long resolveUserId(UserPrincipal principal) {
        return principal.getId();
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<CandidateAnalyticsOverviewDto>> getOverview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) AnalyticsTimeWindow window,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customEnd) {
        Long userId = resolveUserId(principal);
        CandidateAnalyticsOverviewDto dto = analyticsService.getOverview(userId, window, customStart, customEnd);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/funnel")
    public ResponseEntity<ApiResponse<ApplicationFunnelMetricsDto>> getFunnel(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) AnalyticsTimeWindow window,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customEnd) {
        Long userId = resolveUserId(principal);
        ApplicationFunnelMetricsDto dto = analyticsService.getApplicationFunnel(userId, window, customStart, customEnd);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/interviews")
    public ResponseEntity<ApiResponse<InterviewAnalyticsSummaryDto>> getInterviewAnalytics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) AnalyticsTimeWindow window,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customEnd) {
        Long userId = resolveUserId(principal);
        InterviewAnalyticsSummaryDto dto = analyticsService.getInterviewAnalytics(userId, window, customStart, customEnd);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/response-times")
    public ResponseEntity<ApiResponse<ResponseTimeMetricsDto>> getResponseTimeMetrics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) AnalyticsTimeWindow window,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customEnd) {
        Long userId = resolveUserId(principal);
        ResponseTimeMetricsDto dto = analyticsService.getResponseTimeMetrics(userId, window, customStart, customEnd);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/time-series")
    public ResponseEntity<ApiResponse<List<TimeSeriesDataPointDto>>> getTimeSeries(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "6") int lookbackMonths) {
        Long userId = resolveUserId(principal);
        List<TimeSeriesDataPointDto> list = analyticsService.getTimeSeries(userId, lookbackMonths);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @GetMapping("/comparison")
    public ResponseEntity<ApiResponse<PeriodComparisonDto>> getComparison(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "CURRENT_MONTH") String periodA,
            @RequestParam(defaultValue = "PREVIOUS_MONTH") String periodB) {
        Long userId = resolveUserId(principal);
        PeriodComparisonDto dto = analyticsService.comparePeriods(userId, periodA, periodB);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/drill-down")
    public ResponseEntity<ApiResponse<AnalyticsDrillDownPageDto>> getDrillDown(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "ALL") String stageOrStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = resolveUserId(principal);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        AnalyticsDrillDownPageDto dto = analyticsService.getDrillDown(userId, stageOrStatus, pageable);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) AnalyticsTimeWindow window,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customEnd) {
        Long userId = resolveUserId(principal);
        byte[] csvBytes = analyticsService.exportAnalyticsCsv(userId, window, customStart, customEnd);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"candidate-career-analytics.csv\"");
        headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");

        return ResponseEntity.ok()
                .headers(headers)
                .body(csvBytes);
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<CandidateAnalyticsPreferencesDto>> getPreferences(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = resolveUserId(principal);
        CandidateAnalyticsPreferencesDto dto = analyticsService.getPreferences(userId);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @PutMapping("/preferences")
    public ResponseEntity<ApiResponse<CandidateAnalyticsPreferencesDto>> updatePreferences(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CandidateAnalyticsPreferencesDto body) {
        Long userId = resolveUserId(principal);
        CandidateAnalyticsPreferencesDto dto = analyticsService.updatePreferences(userId, body);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/entitlements")
    public ResponseEntity<ApiResponse<AnalyticsEntitlementsDto>> getEntitlements(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = resolveUserId(principal);
        AnalyticsEntitlementsDto dto = analyticsService.getEntitlements(userId);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
}

