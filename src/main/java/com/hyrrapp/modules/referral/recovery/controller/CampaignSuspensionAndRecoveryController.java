package com.hyrrapp.modules.referral.recovery.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.ReferralCampaignDto;
import com.hyrrapp.modules.referral.recovery.dto.*;
import com.hyrrapp.modules.referral.recovery.service.CampaignSuspensionAndRecoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}")
@RequiredArgsConstructor
public class CampaignSuspensionAndRecoveryController {

    private final CampaignSuspensionAndRecoveryService service;

    @PostMapping("/suspend")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> suspendCampaign(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody SuspendCampaignRequest request,
            Authentication authentication) {

        log.info("Received request to suspend campaign id={} for companyId={}", campaignId, companyId);
        ReferralCampaignDto dto = service.suspendCampaign(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral campaign administratively suspended successfully", dto));
    }

    @PostMapping("/resume")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> resumeCampaign(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @RequestBody(required = false) ResumeCampaignRequest request,
            Authentication authentication) {

        log.info("Received request to resume campaign id={} for companyId={}", campaignId, companyId);
        ReferralCampaignDto dto = service.resumeCampaign(companyId, campaignId, request != null ? request : new ResumeCampaignRequest(), authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral campaign resumed successfully", dto));
    }

    @PostMapping("/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignCancellationStatusDto>> cancelCampaign(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody CancelCampaignRequest request,
            Authentication authentication) {

        log.info("Received request to cancel campaign id={} for companyId={}", campaignId, companyId);
        CampaignCancellationStatusDto status = service.cancelCampaign(companyId, campaignId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral campaign cancelled and uncommitted reservations dispositioned", status));
    }

    @GetMapping("/cancellation-status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CampaignCancellationStatusDto>> getCancellationStatus(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            Authentication authentication) {

        CampaignCancellationStatusDto status = service.getCancellationStatus(companyId, campaignId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign cancellation status retrieved", status));
    }

    @GetMapping("/recoverable-budget")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RecoverableBudgetDto>> getRecoverableBudget(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            Authentication authentication) {

        RecoverableBudgetDto dto = service.getRecoverableBudget(companyId, campaignId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign recoverable budget retrieved", dto));
    }

    @PostMapping("/budget-recovery")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignBudgetRecoveryDto>> recoverUnusedBudget(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @Valid @RequestBody(required = false) RecoverUnusedBudgetRequest request,
            Authentication authentication) {

        log.info("Received request to recover unused budget for campaign id={} companyId={}", campaignId, companyId);
        CampaignBudgetRecoveryDto recovery = service.recoverUnusedBudget(
                companyId,
                campaignId,
                request != null ? request : new RecoverUnusedBudgetRequest(),
                authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Eligible unused campaign budget recovered to company funding account", recovery));
    }

    @GetMapping("/budget-recoveries")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<CampaignBudgetRecoveryDto>>> listRecoveries(
            @PathVariable Long companyId,
            @PathVariable Long campaignId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<CampaignBudgetRecoveryDto> recoveries = service.listRecoveries(companyId, campaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Campaign budget recovery history retrieved", recoveries));
    }
}

