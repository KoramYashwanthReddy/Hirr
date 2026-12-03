package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.analytics.*;
import com.hyrrapp.modules.billing.entity.RevenueMetricSnapshotEntity;
import com.hyrrapp.modules.billing.service.SubscriptionRevenueAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/super-admin/billing/analytics")
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminRevenueAnalyticsController {

    private final SubscriptionRevenueAnalyticsService revenueAnalyticsService;

    @GetMapping({"/summary", "/overview"})
    public ResponseEntity<ApiResponse<RevenueExecutiveSummaryDto>> getRevenueSummary(
            @RequestParam(required = false, defaultValue = "current_month") String period,
            @RequestParam(required = false, defaultValue = "INR") String currency,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        RevenueExecutiveSummaryDto summary = revenueAnalyticsService.getRevenueSummary(period, currency, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Revenue analytics summary retrieved", summary));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<List<RevenueTrendPointDto>>> getRevenueTrends(
            @RequestParam(required = false, defaultValue = "INR") String currency,
            @RequestParam(required = false, defaultValue = "6") int months) {
        List<RevenueTrendPointDto> trends = revenueAnalyticsService.getRevenueTrends(currency, months);
        return ResponseEntity.ok(ApiResponse.success("Revenue trend points retrieved", trends));
    }

    @GetMapping("/by-plan")
    public ResponseEntity<ApiResponse<List<RevenuePlanBreakdownDto>>> getRevenueByPlan(
            @RequestParam(required = false, defaultValue = "INR") String currency) {
        List<RevenuePlanBreakdownDto> breakdown = revenueAnalyticsService.getRevenueByPlan(currency);
        return ResponseEntity.ok(ApiResponse.success("Revenue by plan breakdown retrieved", breakdown));
    }

    @GetMapping("/by-interval")
    public ResponseEntity<ApiResponse<List<RevenueIntervalBreakdownDto>>> getRevenueByInterval(
            @RequestParam(required = false, defaultValue = "INR") String currency) {
        List<RevenueIntervalBreakdownDto> breakdown = revenueAnalyticsService.getRevenueByInterval(currency);
        return ResponseEntity.ok(ApiResponse.success("Revenue by billing interval breakdown retrieved", breakdown));
    }

    @GetMapping("/by-segment")
    public ResponseEntity<ApiResponse<List<RevenueSegmentBreakdownDto>>> getRevenueBySegment(
            @RequestParam(required = false, defaultValue = "INR") String currency) {
        List<RevenueSegmentBreakdownDto> breakdown = revenueAnalyticsService.getRevenueBySegment(currency);
        return ResponseEntity.ok(ApiResponse.success("Revenue by customer segment breakdown retrieved", breakdown));
    }

    @GetMapping("/drilldown")
    public ResponseEntity<ApiResponse<Page<ContributingSubscriptionDto>>> getContributingSubscriptions(
            @RequestParam(required = false, defaultValue = "INR") String currency,
            @RequestParam(required = false) Long planId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        Page<ContributingSubscriptionDto> subscriptions = revenueAnalyticsService.getContributingSubscriptions(currency, planId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Contributing subscriptions retrieved", subscriptions));
    }

    @GetMapping("/snapshots")
    public ResponseEntity<ApiResponse<List<RevenueMetricSnapshotEntity>>> getRecentSnapshots(
            @RequestParam(required = false, defaultValue = "INR") String currency) {
        List<RevenueMetricSnapshotEntity> snapshots = revenueAnalyticsService.getRecentSnapshots(currency);
        return ResponseEntity.ok(ApiResponse.success("Recent revenue snapshots retrieved", snapshots));
    }

    @PostMapping("/snapshots/generate")
    public ResponseEntity<ApiResponse<RevenueMetricSnapshotEntity>> generateSnapshot(
            @Valid @RequestBody RevenueSnapshotGenerateRequest request) {
        RevenueMetricSnapshotEntity snapshot = revenueAnalyticsService.generateSnapshot(request);
        return ResponseEntity.ok(ApiResponse.success("Revenue snapshot generated successfully", snapshot));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportRevenueReport(
            @RequestParam(required = false, defaultValue = "current_month") String period,
            @RequestParam(required = false, defaultValue = "INR") String currency,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        byte[] csvBytes = revenueAnalyticsService.exportRevenueReportCsv(period, currency, actor);

        String filename = "hyrrapp-revenue-analytics-" + currency.toLowerCase() + "-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }
}
