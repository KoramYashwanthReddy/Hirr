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
 * Company-scoped Referral Performance Analytics Controller (Module 89).
 * Strictly guarantees tenant isolation: company owners, admins, and recruiters
 * can only view conversion funnel metrics, campaign analytics, and credit transactions
 * pertaining strictly to their authorized company tenant.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/company/{companyId}/referrals/analytics", "/api/company/{companyId}/referrals/analytics", "/api/v1/companies/{companyId}/referrals/analytics"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
public class CompanyReferralAnalyticsController {

    private final ReferralPerformanceAnalyticsService analyticsService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralAnalyticsOverviewDto>> getCompanyOverview(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("Get company referral analytics overview companyId={}, campaignId={}", companyId, campaignId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        ReferralAnalyticsOverviewDto overview = analyticsService.getOverview(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Company referral analytics overview retrieved successfully", overview));
    }

    @GetMapping("/funnel")
    public ResponseEntity<ApiResponse<ReferralConversionFunnelDto>> getCompanyConversionFunnel(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("Get company conversion funnel companyId={}, campaignId={}", companyId, campaignId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        ReferralConversionFunnelDto funnel = analyticsService.getConversionFunnel(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Company referral conversion funnel retrieved successfully", funnel));
    }

    @GetMapping("/distribution")
    public ResponseEntity<ApiResponse<ReferralStatusDistributionDto>> getCompanyStatusDistribution(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("Get company status distribution companyId={}, campaignId={}", companyId, campaignId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        ReferralStatusDistributionDto distribution = analyticsService.getStatusDistribution(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Company status distribution retrieved successfully", distribution));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<ReferralPerformanceTrendDto>> getCompanyPerformanceTrends(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "DAILY") String interval,
            Authentication authentication
    ) {
        log.debug("Get company performance trends interval={}, companyId={}", interval, companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .interval(interval)
                .build();

        ReferralPerformanceTrendDto trends = analyticsService.getTrends(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Company performance trends retrieved successfully", trends));
    }

    @GetMapping("/campaigns")
    public ResponseEntity<ApiResponse<Page<CampaignPerformanceDto>>> getCompanyCampaignPerformance(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("Get company campaign performance companyId={}", companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        Page<CampaignPerformanceDto> page = analyticsService.getCampaignPerformance(authentication, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company campaign performance retrieved successfully", page));
    }

    @GetMapping("/referrers")
    public ResponseEntity<ApiResponse<Page<ReferrerPerformanceDto>>> getCompanyReferrerPerformance(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("Get company referrer performance companyId={}", companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        Page<ReferrerPerformanceDto> page = analyticsService.getReferrerPerformance(authentication, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company referrer performance retrieved successfully", page));
    }

    @GetMapping("/credits")
    public ResponseEntity<ApiResponse<HirrCreditsAnalyticsDto>> getCompanyCreditAnalytics(
            @PathVariable Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication authentication
    ) {
        log.debug("Get company Hirr Credits analytics companyId={}", companyId);
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(companyId)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        HirrCreditsAnalyticsDto credits = analyticsService.getCreditAnalytics(authentication, filter);
        return ResponseEntity.ok(ApiResponse.success("Company Hirr Credits analytics retrieved successfully", credits));
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> exportCompanyAnalyticsReport(
            @PathVariable Long companyId,
            @Valid @RequestBody AnalyticsExportRequestDto request,
            Authentication authentication
    ) {
        log.info("Export company analytics report companyId={}, type={}", companyId, request.getReportType());
        // Enforce company tenant on request
        request.setCompanyId(companyId);
        AnalyticsExportResultDto result = analyticsService.exportReport(authentication, request);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + result.getFileName() + "\"")
                .header("X-Record-Count", String.valueOf(result.getRecordCount()))
                .header("X-Checksum-SHA256", result.getChecksumSha256())
                .contentType(MediaType.parseMediaType(result.getContentType()))
                .body(result.getContent());
    }
}

