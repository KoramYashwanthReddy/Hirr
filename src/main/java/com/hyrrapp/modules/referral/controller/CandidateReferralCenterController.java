package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.CandidateReferralDashboardService;
import com.hyrrapp.modules.referral.service.CandidateReferralProgressService;
import com.hyrrapp.modules.referral.service.CandidateReferralSharingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Unified Candidate Referral Center REST Controller (Modules 73, 74 & 75).
 * Handles personalized dashboard telemetry, campaign discovery, referral link sharing,
 * and comprehensive referral progress tracking & lifecycle visualization.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/candidate-center")
@RequiredArgsConstructor
public class CandidateReferralCenterController {

    private final CandidateReferralDashboardService dashboardService;
    private final CandidateReferralSharingService sharingService;
    private final CandidateReferralProgressService progressService;

    /**
     * Module 73: Personalized Candidate Referral Dashboard.
     */
    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateReferralDashboardDto>> getCandidateDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            Authentication authentication
    ) {
        log.info("REST: Fetching candidate referral center dashboard for authenticated user");
        CandidateReferralDashboardDto dashboard = dashboardService.getCandidateReferralDashboard(
                fromDate, toDate, authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Candidate referral dashboard retrieved successfully", dashboard));
    }

    /**
     * Module 74: Browse & Search Active Referral Campaigns.
     */
    @GetMapping("/campaigns/discover")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CandidateCampaignDiscoveryDto>>> discoverCampaigns(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication
    ) {
        log.info("REST: Candidate discovering campaigns with search='{}', companyId={}, page={}, size={}",
                search, companyId, page, size);
        int pageSize = Math.max(1, Math.min(size, 50));
        Page<CandidateCampaignDiscoveryDto> campaigns = sharingService.discoverCampaigns(
                authentication, search, companyId, PageRequest.of(page, pageSize)
        );
        return ResponseEntity.ok(ApiResponse.success("Discovered referral campaigns successfully", campaigns));
    }

    /**
     * Module 74: Create or Idempotently Retrieve Referral Link.
     */
    @PostMapping("/links")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateReferralLinkResponseDto>> createOrGetReferralLink(
            @Valid @RequestBody CreateOrGetReferralLinkRequest request,
            Authentication authentication
    ) {
        log.info("REST: Creating or retrieving referral link for campaignId={}, jobId={}",
                request.getCampaignId(), request.getJobId());
        CandidateReferralLinkResponseDto link = sharingService.createOrGetReferralLink(
                authentication, request
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral link processed successfully", link));
    }

    /**
     * Module 74: Retrieve Formatted Sharing Drawer Content for Campaign.
     */
    @GetMapping("/campaigns/{campaignId}/share-details")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateReferralLinkResponseDto>> getSharingDetails(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long jobId,
            Authentication authentication
    ) {
        log.info("REST: Fetching sharing drawer details for campaignId={}, jobId={}", campaignId, jobId);
        CandidateReferralLinkResponseDto details = sharingService.getSharingDetails(
                authentication, campaignId, jobId
        );
        return ResponseEntity.ok(ApiResponse.success("Referral sharing details retrieved successfully", details));
    }

    /**
     * Module 75: Referral Progress Tracker Summary Metrics.
     */
    @GetMapping("/progress/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateReferralProgressSummaryDto>> getProgressSummary(
            Authentication authentication
    ) {
        log.info("REST: Fetching referral progress summary metrics for authenticated candidate");
        CandidateReferralProgressSummaryDto summary = progressService.getProgressSummary(authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral progress summary retrieved successfully", summary));
    }

    /**
     * Module 75: Paginated Referral Progress List with Stage Filtering.
     */
    @GetMapping("/progress")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CandidateReferralProgressItemDto>>> getReferralProgressList(
            @RequestParam(required = false) String stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication
    ) {
        log.info("REST: Fetching referral progress list with stage='{}', page={}, size={}", stage, page, size);
        int pageSize = Math.max(1, Math.min(size, 50));
        Page<CandidateReferralProgressItemDto> progressPage = progressService.getReferralProgressList(
                authentication, stage, PageRequest.of(page, pageSize)
        );
        return ResponseEntity.ok(ApiResponse.success("Referral progress list retrieved successfully", progressPage));
    }

    /**
     * Module 75: Detailed Referral Lifecycle & Milestone Timeline for Single Referral.
     */
    @GetMapping("/progress/{submissionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateReferralProgressItemDto>> getReferralProgressDetail(
            @PathVariable Long submissionId,
            Authentication authentication
    ) {
        log.info("REST: Fetching detailed referral progress and timeline for submissionId={}", submissionId);
        CandidateReferralProgressItemDto detail = progressService.getReferralProgressDetail(
                authentication, submissionId
        );
        return ResponseEntity.ok(ApiResponse.success("Referral progress details retrieved successfully", detail));
    }
}
