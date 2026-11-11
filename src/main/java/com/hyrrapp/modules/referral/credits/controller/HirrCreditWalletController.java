package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
 * REST Controller for Unified Hirr Credits Wallet Architecture & Account Ownership Management (Module 60).
 *
 * Exposes wallet provisioning, self-service individual wallet retrieval, company wallet retrieval,
 * platform promotional wallet management, lifecycle status transitions, and controlled backfill.
 * Does NOT expose arbitrary balance mutation endpoints.
 */
@RestController
@RequestMapping("/api/v1/hirr-credit-wallets")
@RequiredArgsConstructor
public class HirrCreditWalletController {

    private final HirrCreditWalletService walletService;

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> getMyIndividualWallet(
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.getMyIndividualWallet(authentication);
        return ResponseEntity.ok(ApiResponse.success("Authenticated user Hirr Credits wallet retrieved", summary));
    }

    /**
     * Module 76: Candidate Referral Rewards Status View.
     * Retrieves the authenticated candidate's referral reward statuses with safe user-facing labels and enriched context.
     */
    @GetMapping("/me/rewards")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CandidateCreditRewardDto>>> getMyCreditRewards(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        Page<CandidateCreditRewardDto> rewards = walletService.getMyCreditRewards(status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Authenticated user credit rewards retrieved", rewards));
    }

    @GetMapping("/users/{userId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> getIndividualWallet(
            @PathVariable Long userId,
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.getIndividualWallet(userId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Individual Hirr Credits wallet retrieved", summary));
    }

    @GetMapping("/companies/{companyId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> getCompanyWallet(
            @PathVariable Long companyId,
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.getCompanyWallet(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company Hirr Credits wallet retrieved", summary));
    }

    @GetMapping("/{walletReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> getWalletByReference(
            @PathVariable String walletReference,
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.getWalletByReference(walletReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits wallet retrieved", summary));
    }

    @GetMapping("/platform")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<HirrCreditWalletSummaryDto>>> listPlatformWallets(
            Authentication authentication
    ) {
        List<HirrCreditWalletSummaryDto> wallets = walletService.listPlatformWallets(authentication);
        return ResponseEntity.ok(ApiResponse.success("Platform promotional Hirr Credits wallets retrieved", wallets));
    }

    @GetMapping("/platform/{platformWalletCode}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> getPlatformWallet(
            @PathVariable String platformWalletCode,
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.getPlatformWallet(platformWalletCode, authentication);
        return ResponseEntity.ok(ApiResponse.success("Platform promotional Hirr Credits wallet retrieved", summary));
    }

    @PostMapping("/provision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> provisionWallet(
            @Valid @RequestBody ProvisionCreditWalletRequest request,
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.provisionWallet(request, authentication);
        HttpStatus status = summary.isIdempotentReplay() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .body(ApiResponse.success("Hirr Credits wallet provisioned", summary));
    }

    @PostMapping("/{walletReference}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> transitionWalletStatus(
            @PathVariable String walletReference,
            @Valid @RequestBody TransitionCreditWalletStatusRequest request,
            Authentication authentication
    ) {
        HirrCreditWalletSummaryDto summary = walletService.transitionWalletStatus(walletReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits wallet status updated", summary));
    }

    @PostMapping("/backfill")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<WalletBackfillResultDto>> backfillEligibleWallets(
            @Valid @RequestBody(required = false) BackfillCreditWalletsRequest request,
            Authentication authentication
    ) {
        WalletBackfillResultDto result = walletService.backfillEligibleWallets(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits wallet backfill completed", result));
    }
}

