package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.service.ReferralCampaignJobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Module 11: Job-Specific Referral Campaign Configuration.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/campaigns/{campaignId}")
@RequiredArgsConstructor
public class ReferralCampaignJobController {

    private final ReferralCampaignJobService campaignJobService;

    @GetMapping("/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralCampaignJobDto>>> getAssociatedJobs(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ReferralCampaignJobStatus status,
            Authentication authentication) {

        log.info("REST: Fetching associated jobs for campaign id={}, companyId={}, status={}", campaignId, companyId, status);
        List<ReferralCampaignJobDto> jobs = campaignJobService.getAssociatedJobs(
                authentication, companyId, campaignId, status);

        return ResponseEntity.ok(ApiResponse.success("Associated campaign jobs retrieved successfully", jobs));
    }

    @PostMapping("/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignJobDto>> associateJob(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody AssociateJobToCampaignRequest request,
            Authentication authentication) {

        log.info("REST: Associating job id={} to campaign id={}, companyId={}", request.getJobId(), campaignId, companyId);
        ReferralCampaignJobDto created = campaignJobService.associateJob(
                authentication, companyId, campaignId, request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job associated to referral campaign successfully", created));
    }

    @PutMapping("/jobs/{jobId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignJobDto>> updateJobAssociation(
            @PathVariable Long campaignId,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody UpdateCampaignJobRequest request,
            Authentication authentication) {

        log.info("REST: Updating job association for campaign id={}, jobId={}, companyId={}", campaignId, jobId, companyId);
        ReferralCampaignJobDto updated = campaignJobService.updateJobAssociation(
                authentication, companyId, campaignId, jobId, request);

        return ResponseEntity.ok(ApiResponse.success("Campaign job association updated successfully", updated));
    }

    @DeleteMapping("/jobs/{jobId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignJobDto>> removeJobAssociation(
            @PathVariable Long campaignId,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Removing job association for campaign id={}, jobId={}, companyId={}", campaignId, jobId, companyId);
        ReferralCampaignJobDto removed = campaignJobService.removeJobAssociation(
                authentication, companyId, campaignId, jobId);

        return ResponseEntity.ok(ApiResponse.success("Campaign job association removed successfully", removed));
    }

    @GetMapping("/available-jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<AvailableJobSummaryDto>>> searchAvailableJobs(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String query,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        log.info("REST: Searching available jobs for campaign id={}, companyId={}, query={}", campaignId, companyId, query);
        Page<AvailableJobSummaryDto> page = campaignJobService.searchAvailableJobs(
                authentication, companyId, campaignId, query, pageable);

        return ResponseEntity.ok(ApiResponse.success("Available jobs retrieved successfully", page));
    }
}

