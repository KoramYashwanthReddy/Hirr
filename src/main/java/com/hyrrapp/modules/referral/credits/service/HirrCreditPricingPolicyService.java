package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Configurable Hirr Credits Valuation, Pricing Rules & Redemption Policy Engine (Module 65).
 */
public interface HirrCreditPricingPolicyService {

    // -------------------------------------------------------------------------
    // 1. Credit Valuation Policies (Section 3)
    // -------------------------------------------------------------------------

    CreditValuationPolicyDto createOrVersionValuationPolicy(
            CreateCreditValuationPolicyRequest request,
            Authentication authentication
    );

    CreditValuationPolicyDto activateValuationPolicy(
            Long valuationPolicyId,
            Authentication authentication
    );

    CreditValuationPolicyDto getActiveValuationPolicy(String valuationCode);

    List<CreditValuationPolicyDto> listValuationPolicies(
            String valuationCode,
            Authentication authentication
    );

    // -------------------------------------------------------------------------
    // 2. Pricing Policy Lifecycle & Versioning (Sections 4, 8, 9, 12)
    // -------------------------------------------------------------------------

    CreditRedemptionPricingPolicyDto createDraftPricingPolicy(
            CreateCreditPricingPolicyRequest request,
            Authentication authentication
    );

    CreditRedemptionPricingPolicyDto updateDraftPricingPolicy(
            Long policyId,
            UpdateCreditPricingPolicyDraftRequest request,
            Authentication authentication
    );

    CreditPolicyValidationResultDto validatePricingPolicy(
            Long policyId,
            Authentication authentication
    );

    CreditRedemptionPricingPolicyDto publishPricingPolicy(
            Long policyId,
            Authentication authentication
    );

    CreditRedemptionPricingPolicyDto disablePricingPolicy(
            Long policyId,
            String reason,
            Authentication authentication
    );

    CreditRedemptionPricingPolicyDto rollbackPricingPolicy(
            String policyCode,
            Integer targetVersion,
            String reason,
            Authentication authentication
    );

    List<CreditRedemptionPricingPolicyDto> listPricingPolicies(
            Long companyId,
            RedeemableFeatureType featureType,
            CreditPolicyStatus status,
            Authentication authentication
    );

    List<CreditRedemptionPricingPolicyDto> getPolicyVersionHistory(
            String policyCode,
            Authentication authentication
    );

    // -------------------------------------------------------------------------
    // 3. Authoritative Price Calculation, Precedence & Eligibility (Sections 5, 6, 7)
    // -------------------------------------------------------------------------

    CreditPricingDecisionDto calculateRedemptionPrice(
            CalculateCreditPriceRequest request,
            Authentication authentication
    );

    CreditPricingDecisionDto getPricingDecisionByReference(
            String decisionReference,
            Authentication authentication
    );

    // -------------------------------------------------------------------------
    // 4. Module 64 Reservation Integration (Section 10)
    // -------------------------------------------------------------------------

    CreditReservationDto reserveCreditsForPricingDecision(
            ReserveCreditsFromPricingDecisionRequest request,
            Authentication authentication
    );
}

