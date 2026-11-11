package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditSubscriptionRedemptionService;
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
 * REST Controller for Module 66 — Subscription Plan Redemption & Entitlement Activation Integration.
 * Coordinates authoritative credit pricing (Module 65), credit reservation & consumption (Module 64),
 * and subscription & entitlement activation without bypassing tenant or wallet boundaries.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/credit-subscription-redemptions")
@RequiredArgsConstructor
public class HirrCreditSubscriptionRedemptionController {

    private final HirrCreditSubscriptionRedemptionService redemptionService;

    /**
     * Lists subscription plans and active plan versions eligible for Hirr Credits redemption
     * for the authenticated user or company context.
     */
    @GetMapping("/plans")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CreditRedeemableSubscriptionPlanDto>>> listRedeemableSubscriptionPlans(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        List<CreditRedeemableSubscriptionPlanDto> plans = redemptionService.listRedeemableSubscriptionPlans(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit-redeemable subscription plans retrieved successfully", plans));
    }

    /**
     * Previews a subscription plan redemption using Hirr Credits without reserving or deducting credits.
     */
    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SubscriptionCreditRedemptionPreviewDto>> previewSubscriptionRedemption(
            @Valid @RequestBody PreviewSubscriptionCreditRedemptionRequest request,
            Authentication authentication
    ) {
        SubscriptionCreditRedemptionPreviewDto preview = redemptionService.previewSubscriptionRedemption(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Subscription credit redemption preview evaluated successfully", preview));
    }

    /**
     * Submits an idempotent Hirr Credits subscription plan redemption, reserving and consuming credits
     * and activating the corresponding subscription and entitlements.
     */
    @PostMapping("/redeem")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SubscriptionCreditRedemptionResultDto>> redeemSubscriptionPlan(
            @Valid @RequestBody SubmitSubscriptionCreditRedemptionRequest request,
            Authentication authentication
    ) {
        SubscriptionCreditRedemptionResultDto result = redemptionService.redeemSubscriptionPlan(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Subscription plan redeemed with Hirr Credits and activated successfully", result));
    }

    /**
     * Retrieves a subscription credit redemption record by its redemption reference.
     */
    @GetMapping("/{redemptionReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SubscriptionCreditRedemptionResultDto>> getRedemptionByReference(
            @PathVariable String redemptionReference,
            Authentication authentication
    ) {
        SubscriptionCreditRedemptionResultDto result = redemptionService.getRedemptionByReference(redemptionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Subscription credit redemption retrieved successfully", result));
    }

    /**
     * Lists subscription credit redemptions for the authenticated user or company account.
     */
    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SubscriptionCreditRedemptionResultDto>>> listAccountRedemptions(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        List<SubscriptionCreditRedemptionResultDto> history = redemptionService.listAccountRedemptions(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Subscription credit redemption history retrieved successfully", history));
    }

    /**
     * Retries or recovers an interrupted or compensation-pending subscription credit redemption.
     */
    @PostMapping("/{redemptionReference}/retry")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SubscriptionCreditRedemptionResultDto>> retryOrRecoverRedemption(
            @PathVariable String redemptionReference,
            Authentication authentication
    ) {
        SubscriptionCreditRedemptionResultDto result = redemptionService.retryOrRecoverRedemption(redemptionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Subscription credit redemption recovery processed successfully", result));
    }

    /**
     * Cancels an in-progress or reserved subscription credit redemption and releases any held credit reservation.
     */
    @PostMapping("/{redemptionReference}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SubscriptionCreditRedemptionResultDto>> cancelRedemption(
            @PathVariable String redemptionReference,
            @RequestParam(required = false) String reason,
            Authentication authentication
    ) {
        SubscriptionCreditRedemptionResultDto result = redemptionService.cancelRedemption(redemptionReference, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Subscription credit redemption cancelled successfully", result));
    }
}

