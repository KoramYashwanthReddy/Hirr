package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.retention.*;
import com.hyrrapp.modules.billing.entity.RetentionMetricSnapshotEntity;
import com.hyrrapp.modules.billing.service.SubscriptionRetentionAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/super-admin/billing/retention")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
public class SuperAdminRetentionAnalyticsController {

    private final SubscriptionRetentionAnalyticsService retentionAnalyticsService;

    @GetMapping({"/summary", "/overview"})
    public ResponseEntity<ApiResponse<RetentionExecutiveSummaryDto>> getExecutiveSummary(
            @RequestParam(required = false, defaultValue = "current_month") String period,
            @RequestParam(required = false, defaultValue = "INR") String currency,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        RetentionExecutiveSummaryDto summary = retentionAnalyticsService.getExecutiveSummary(period, currency, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Retention and churn summary retrieved", summary));
    }

    @GetMapping("/cohorts")
    public ResponseEntity<ApiResponse<CohortMatrixDto>> getCohortRetentionMatrix(
            @RequestParam(required = false, defaultValue = "FIRST_PAID") String cohortType,
            @RequestParam(required = false, defaultValue = "6") int lookbackMonths) {
        CohortMatrixDto matrix = retentionAnalyticsService.getCohortRetentionMatrix(cohortType, lookbackMonths);
        return ResponseEntity.ok(ApiResponse.success("Cohort retention matrix retrieved", matrix));
    }

    @GetMapping("/renewals")
    public ResponseEntity<ApiResponse<RenewalPerformanceDto>> getRenewalPerformance(
            @RequestParam(required = false, defaultValue = "current_month") String period) {
        RenewalPerformanceDto performance = retentionAnalyticsService.getRenewalPerformance(period);
        return ResponseEntity.ok(ApiResponse.success("Renewal performance metrics retrieved", performance));
    }

    @GetMapping("/by-plan")
    public ResponseEntity<ApiResponse<List<PlanChurnBreakdownDto>>> getChurnByPlan(
            @RequestParam(required = false, defaultValue = "INR") String currency) {
        List<PlanChurnBreakdownDto> breakdown = retentionAnalyticsService.getChurnByPlan(currency);
        return ResponseEntity.ok(ApiResponse.success("Churn by plan breakdown retrieved", breakdown));
    }

    @GetMapping("/by-segment")
    public ResponseEntity<ApiResponse<List<SegmentChurnBreakdownDto>>> getChurnBySegment(
            @RequestParam(required = false, defaultValue = "INR") String currency) {
        List<SegmentChurnBreakdownDto> breakdown = retentionAnalyticsService.getChurnBySegment(currency);
        return ResponseEntity.ok(ApiResponse.success("Churn by segment breakdown retrieved", breakdown));
    }

    @GetMapping("/drilldown")
    public ResponseEntity<ApiResponse<Page<ChurnedSubscriberDrilldownDto>>> getChurnedSubscribersDrilldown(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<ChurnedSubscriberDrilldownDto> drilldown = retentionAnalyticsService.getChurnedSubscribersDrilldown(
                status, PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.success("Churned subscribers drilldown retrieved", drilldown));
    }

    @GetMapping("/snapshots")
    public ResponseEntity<ApiResponse<List<RetentionMetricSnapshotEntity>>> getRecentSnapshots() {
        List<RetentionMetricSnapshotEntity> snapshots = retentionAnalyticsService.getRecentSnapshots();
        return ResponseEntity.ok(ApiResponse.success("Recent retention snapshots retrieved", snapshots));
    }

    @PostMapping("/snapshots/generate")
    public ResponseEntity<ApiResponse<RetentionMetricSnapshotEntity>> generateSnapshot(
            @Valid @RequestBody RetentionSnapshotGenerateRequest request) {
        RetentionMetricSnapshotEntity snapshot = retentionAnalyticsService.generateSnapshot(request);
        return ResponseEntity.ok(ApiResponse.success("Retention metric snapshot generated successfully", snapshot));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportRetentionReport(
            @RequestParam(required = false, defaultValue = "current_month") String period,
            @RequestParam(required = false, defaultValue = "INR") String currency,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        byte[] csvBytes = retentionAnalyticsService.exportRetentionReportCsv(period, currency, actor);

        String filename = "hyrrapp-retention-analytics-" + currency.toLowerCase() + "-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }
}
