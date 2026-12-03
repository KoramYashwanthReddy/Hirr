package com.hyrrapp.modules.referral.superadmin.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.superadmin.analytics.dto.*;
import com.hyrrapp.modules.referral.superadmin.analytics.service.ReferralPerformanceAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Super Admin Referral Performance Analytics & Enterprise Reporting Controller (Module 89).
 * Provides platform-wide and filtered visibility into referral funnel metrics,
 * campaign ROI, referrer velocity, Hirr Credits flows, and audit-grade exportable reports.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/superadmin/referrals/analytics")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_ANALYTICS_READ') or hasAuthority('REFERRAL_SYSTEM_READ')")
public class SuperAdminReferralAnalyticsController {

    private final ReferralPerformanceAnalyticsService analyticsService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralAnalyticsOverviewDto>> getOverview(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get analytics overview companyId={}, campaignId={}", companyId, campaignId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        ReferralAnalyticsOverviewDto overview = analyticsService.getOverview(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Referral analytics overview retrieved successfully", overview));
    }

    @GetMapping("/funnel")
    public ResponseEntity<ApiResponse<ReferralConversionFunnelDto>> getConversionFunnel(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get conversion funnel companyId={}, campaignId={}", companyId, campaignId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        ReferralConversionFunnelDto funnel = analyticsService.getConversionFunnel(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Referral conversion funnel retrieved successfully", funnel));
    }

    @GetMapping("/distribution")
    public ResponseEntity<ApiResponse<ReferralStatusDistributionDto>> getStatusDistribution(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get status distribution companyId={}, campaignId={}", companyId, campaignId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        ReferralStatusDistributionDto distribution = analyticsService.getStatusDistribution(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Referral status distribution retrieved successfully", distribution));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<ReferralPerformanceTrendDto>> getPerformanceTrends(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "DAILY") String interval,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get performance trends interval={}, companyId={}", interval, companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .interval(interval)
                .build();

        ReferralPerformanceTrendDto trends = analyticsService.getTrends(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Referral performance trends retrieved successfully", trends));
    }

    @GetMapping("/campaigns")
    public ResponseEntity<ApiResponse<Page<CampaignPerformanceDto>>> getCampaignPerformance(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get campaign performance companyId={}", companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        Page<CampaignPerformanceDto> page = analyticsService.getCampaignPerformance(authentication, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Campaign performance analytics retrieved successfully", page));
    }

    @GetMapping("/referrers")
    public ResponseEntity<ApiResponse<Page<ReferrerPerformanceDto>>> getReferrerPerformance(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get referrer performance companyId={}", companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        Page<ReferrerPerformanceDto> page = analyticsService.getReferrerPerformance(authentication, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Referrer performance analytics retrieved successfully", page));
    }

    @GetMapping("/credits")
    public ResponseEntity<ApiResponse<HirrCreditsAnalyticsDto>> getCreditAnalytics(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get Hirr Credits analytics companyId={}", companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        HirrCreditsAnalyticsDto credits = analyticsService.getCreditAnalytics(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits analytics retrieved successfully", credits));
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> exportAnalyticsReport(
            @Valid @RequestBody AnalyticsExportRequestDto request,
            Authentication authentication
    ) {
        log.info("SuperAdmin export analytics report type={}, format={}", request.getReportType(), request.getFormat());
        AnalyticsExportResultDto result = analyticsService.exportReport(authentication, request);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + result.getFileName() + "\"")
                .header("X-Record-Count", String.valueOf(result.getRecordCount()))
                .header("X-Checksum-SHA256", result.getChecksumSha256())
                .contentType(MediaType.parseMediaType(result.getContentType()))
                .body(result.getContent());
    }
}

