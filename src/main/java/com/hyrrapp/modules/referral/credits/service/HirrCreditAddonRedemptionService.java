package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service interface for Module 67 — Add-On Plan Redemption & Feature Entitlement Integration.
 */
public interface HirrCreditAddonRedemptionService {

    /**
     * Lists active add-on plans and feature packages with their Module 65 Hirr Credits pricing
     * and eligibility status for the authenticated user or company.
     */
    List<CreditRedeemableAddonDto> listRedeemableAddons(Long companyId, Authentication authentication);

    /**
     * Previews an add-on redemption with Hirr Credits without reserving or consuming credits.
     */
    AddonCreditRedemptionPreviewDto previewAddonRedemption(
            PreviewAddonCreditRedemptionRequest request,
            Authentication authentication
    );

    /**
     * Executes an idempotent Hirr Credits add-on redemption, reserving and consuming credits
     * and activating the corresponding add-on purchase and feature entitlements.
     */
    AddonCreditRedemptionResultDto redeemAddon(
            SubmitAddonCreditRedemptionRequest request,
            Authentication authentication
    );

    /**
     * Retrieves an add-on credit redemption record by its unique reference.
     */
    AddonCreditRedemptionResultDto getRedemptionByReference(
            String redemptionReference,
            Authentication authentication
    );

    /**
     * Lists historical add-on credit redemptions for the authenticated user or company account.
     */
    List<AddonCreditRedemptionResultDto> listAccountRedemptions(
            Long companyId,
            Authentication authentication
    );

    /**
     * Retries or recovers an interrupted or compensation-pending add-on credit redemption.
     */
    AddonCreditRedemptionResultDto retryOrRecoverRedemption(
            String redemptionReference,
            Authentication authentication
    );

    /**
     * Cancels an in-flight or reserved add-on credit redemption and releases any held credit reservation.
     */
    AddonCreditRedemptionResultDto cancelRedemption(
            String redemptionReference,
            String reason,
            Authentication authentication
    );
}

