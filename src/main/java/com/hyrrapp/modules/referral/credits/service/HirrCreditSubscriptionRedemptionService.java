package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service coordinating Hirr Credits subscription plan redemptions, Module 65 pricing decisions,
 * Module 64 credit reservations & consumption, and authoritative subscription & entitlement activation (Module 66).
 */
public interface HirrCreditSubscriptionRedemptionService {

    /**
     * Lists active subscription plans for the caller's individual or company account along with
     * authoritative credit pricing and eligibility status.
     */
    List<CreditRedeemableSubscriptionPlanDto> listRedeemableSubscriptionPlans(
            Long companyId,
            Authentication authentication
    );

    /**
     * Previews and validates a subscription credit redemption without reserving or consuming credits.
     */
    SubscriptionCreditRedemptionPreviewDto previewSubscriptionRedemption(
            PreviewSubscriptionCreditRedemptionRequest request,
            Authentication authentication
    );

    /**
     * Executes an idempotent subscription credit redemption: validates eligibility and Module 65 pricing,
     * reserves credits via Module 64, activates or updates the subscription and provisions entitlements,
     * consumes reserved credits, and handles failure recovery or reservation release automatically.
     */
    SubscriptionCreditRedemptionResultDto redeemSubscriptionPlan(
            SubmitSubscriptionCreditRedemptionRequest request,
            Authentication authentication
    );

    /**
     * Retrieves a subscription redemption record by its reference with strict ownership/tenant checks.
     */
    SubscriptionCreditRedemptionResultDto getRedemptionByReference(
            String redemptionReference,
            Authentication authentication
    );

    /**
     * Lists subscription redemption history for the authenticated individual or authorized company account.
     */
    List<SubscriptionCreditRedemptionResultDto> listAccountRedemptions(
            Long companyId,
            Authentication authentication
    );

    /**
     * Safely retries, reconciles, or compensates an interrupted, failed, or pending subscription redemption.
     */
    SubscriptionCreditRedemptionResultDto retryOrRecoverRedemption(
            String redemptionReference,
            Authentication authentication
    );

    /**
     * Cancels an uncompleted subscription redemption and releases any active Module 64 credit reservation.
     */
    SubscriptionCreditRedemptionResultDto cancelRedemption(
            String redemptionReference,
            String reason,
            Authentication authentication
    );
}

