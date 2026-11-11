package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.budget.dto.AllocateCampaignBudgetRequest;
import com.hyrrapp.modules.referral.budget.dto.CampaignBudgetDto;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.service.ReferralBudgetAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST API Controller for Module 80:
 * Company Referral Budget, Bounty & Campaign Analytics UI.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/budget-analytics")
@RequiredArgsConstructor
public class ReferralBudgetAnalyticsController {

    private final ReferralBudgetAnalyticsService budgetAnalyticsService;

    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyReferralBudgetOverviewDto>> getCompanyBudgetOverview(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false, defaultValue = "USD") String currency) {

        log.info("REST request for company referral budget overview: companyId={}, currency={}", companyId, currency);
        CompanyReferralBudgetOverviewDto overview = budgetAnalyticsService.getCompanyBudgetOverview(authentication, companyId, currency);
        return ResponseEntity.ok(ApiResponse.success(overview));
    }

    @GetMapping("/campaigns")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CampaignBudgetPerformanceDto>>> listCampaignsPerformance(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ReferralCampaignStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {

        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(page, clampedSize, Sort.by(direction, sortBy));

        log.info("REST request for campaign performance list: companyId={}, status={}, search='{}'", companyId, status, search);
        Page<CampaignBudgetPerformanceDto> result = budgetAnalyticsService.listCampaignsPerformance(
                authentication, companyId, search, status, startDate, endDate, pageable);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/campaigns/{campaignId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignBudgetPerformanceDto>> getCampaignPerformance(
            Authentication authentication,
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {

        log.info("REST request for campaign performance detail: campaignId={}, companyId={}", campaignId, companyId);
        CampaignBudgetPerformanceDto detail = budgetAnalyticsService.getCampaignPerformance(
                authentication, companyId, campaignId, startDate, endDate);

        return ResponseEntity.ok(ApiResponse.success(detail));
    }

    @GetMapping("/campaigns/{campaignId}/allocations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CampaignAllocationHistoryItemDto>>> getCampaignAllocations(
            Authentication authentication,
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId) {

        log.info("REST request for campaign allocation history: campaignId={}, companyId={}", campaignId, companyId);
        List<CampaignAllocationHistoryItemDto> history = budgetAnalyticsService.getCampaignAllocations(
                authentication, companyId, campaignId);

        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @PostMapping("/campaigns/{campaignId}/allocate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignBudgetDto>> allocateCampaignBudget(
            Authentication authentication,
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody AllocateCampaignBudgetRequest request) {

        log.info("REST request to allocate budget to campaignId={}, amount={}", campaignId, request.getAmount());
        CampaignBudgetDto updated = budgetAnalyticsService.allocateCampaignBudget(
                authentication, companyId, campaignId, request);

        return ResponseEntity.ok(ApiResponse.success("Campaign budget allocated successfully", updated));
    }

    @PostMapping("/campaigns/{campaignId}/reward-config")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignBudgetPerformanceDto>> updateCampaignRewardConfig(
            Authentication authentication,
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CampaignRewardConfigUpdateRequest request) {

        log.info("REST request to update reward config for campaignId={}, defaultReward={}", campaignId, request.getDefaultCreditReward());
        CampaignBudgetPerformanceDto updated = budgetAnalyticsService.updateCampaignRewardConfig(
                authentication, companyId, campaignId, request);

        return ResponseEntity.ok(ApiResponse.success("Campaign reward configuration updated successfully", updated));
    }

    @GetMapping("/comparison")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CampaignComparisonSummaryDto>> compareCampaigns(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) List<Long> campaignIds) {

        log.info("REST request to compare campaigns: companyId={}, campaignIds={}", companyId, campaignIds);
        CampaignComparisonSummaryDto comparison = budgetAnalyticsService.compareCampaigns(
                authentication, companyId, campaignIds);

        return ResponseEntity.ok(ApiResponse.success(comparison));
    }
}

