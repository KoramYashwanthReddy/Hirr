package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditAddonRedemptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Module 67 — Add-On Plan Redemption & Feature Entitlement Integration.
 * Coordinates authoritative add-on credit pricing (Module 65), credit reservation & consumption (Module 64),
 * and add-on purchase & feature entitlement activation without bypassing wallet or tenant boundaries.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/credit-addon-redemptions")
@RequiredArgsConstructor
public class HirrCreditAddonRedemptionController {

    private final HirrCreditAddonRedemptionService addonRedemptionService;

    /**
     * Lists active add-on plans and feature packages eligible for Hirr Credits redemption
     * for the authenticated user or company context.
     */
    @GetMapping("/addons")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CreditRedeemableAddonDto>>> listRedeemableAddons(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        List<CreditRedeemableAddonDto> addons = addonRedemptionService.listRedeemableAddons(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit-redeemable add-on plans retrieved successfully", addons));
    }

    /**
     * Previews an add-on plan redemption using Hirr Credits without reserving or deducting credits.
     */
    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AddonCreditRedemptionPreviewDto>> previewAddonRedemption(
            @Valid @RequestBody PreviewAddonCreditRedemptionRequest request,
            Authentication authentication
    ) {
        AddonCreditRedemptionPreviewDto preview = addonRedemptionService.previewAddonRedemption(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Add-on credit redemption preview evaluated successfully", preview));
    }

    /**
     * Submits an idempotent Hirr Credits add-on redemption, reserving and consuming credits
     * and activating the corresponding add-on purchase and feature entitlements.
     */
    @PostMapping("/redeem")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AddonCreditRedemptionResultDto>> redeemAddon(
            @Valid @RequestBody SubmitAddonCreditRedemptionRequest request,
            Authentication authentication
    ) {
        AddonCreditRedemptionResultDto result = addonRedemptionService.redeemAddon(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Add-on plan redeemed with Hirr Credits and activated successfully", result));
    }

    /**
     * Retrieves an add-on credit redemption record by its redemption reference.
     */
    @GetMapping("/{redemptionReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AddonCreditRedemptionResultDto>> getRedemptionByReference(
            @PathVariable String redemptionReference,
            Authentication authentication
    ) {
        AddonCreditRedemptionResultDto result = addonRedemptionService.getRedemptionByReference(redemptionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Add-on credit redemption retrieved successfully", result));
    }

    /**
     * Lists add-on credit redemptions for the authenticated user or company account.
     */
    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<AddonCreditRedemptionResultDto>>> listAccountRedemptions(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        List<AddonCreditRedemptionResultDto> history = addonRedemptionService.listAccountRedemptions(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Add-on credit redemption history retrieved successfully", history));
    }

    /**
     * Retries or recovers an interrupted or compensation-pending add-on credit redemption.
     */
    @PostMapping("/{redemptionReference}/retry")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AddonCreditRedemptionResultDto>> retryOrRecoverRedemption(
            @PathVariable String redemptionReference,
            Authentication authentication
    ) {
        AddonCreditRedemptionResultDto result = addonRedemptionService.retryOrRecoverRedemption(redemptionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Add-on credit redemption recovery processed successfully", result));
    }

    /**
     * Cancels an in-progress or reserved add-on credit redemption and releases any held credit reservation.
     */
    @PostMapping("/{redemptionReference}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AddonCreditRedemptionResultDto>> cancelRedemption(
            @PathVariable String redemptionReference,
            @RequestParam(required = false) String reason,
            Authentication authentication
    ) {
        AddonCreditRedemptionResultDto result = addonRedemptionService.cancelRedemption(redemptionReference, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Add-on credit redemption cancelled successfully", result));
    }
}

