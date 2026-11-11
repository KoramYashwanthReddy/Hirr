package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Authoritative service for referral credit award eligibility validation,
 * duplicate prevention, and atomic issuance through the immutable ledger (Module 62).
 */
public interface ReferralCreditAwardIssuanceService {

    /**
     * Evaluates whether a referral submission satisfies the qualification conditions
     * for a credit reward without committing an award or ledger transaction.
     */
    ReferralAwardEligibilityResultDto evaluateEligibility(
            EvaluateReferralAwardEligibilityRequest request,
            Authentication authentication
    );

    /**
     * Atomically executes the award issuance workflow: validates eligibility,
     * provisions or resolves the recipient wallet, commits an immutable ledger transaction
     * via Module 61's ledger engine, and links the award to the ledger transaction.
     */
    ReferralCreditAwardDetailDto issueCreditAward(
            IssueCreditAwardWorkflowRequest request,
            Authentication authentication
    );

    /**
     * Approves an award currently in PENDING_APPROVAL status and executes its ledger issuance.
     */
    ReferralCreditAwardDetailDto approveCreditAward(
            String creditAwardReference,
            ApproveCreditAwardRequest request,
            Authentication authentication
    );

    /**
     * Rejects an award with a recorded rejection reason and transitions it to REJECTED.
     */
    ReferralCreditAwardDetailDto rejectCreditAward(
            String creditAwardReference,
            RejectCreditAwardRequest request,
            Authentication authentication
    );

    /**
     * Re-evaluates an award currently in TEMPORARILY_BLOCKED, PENDING_APPROVAL, or REJECTED status.
     */
    ReferralCreditAwardDetailDto reEvaluateCreditAward(
            String creditAwardReference,
            ReEvaluateCreditAwardRequest request,
            Authentication authentication
    );

    /**
     * Retrieves an award by its unique business reference.
     */
    ReferralCreditAwardDetailDto getCreditAward(
            String creditAwardReference,
            Authentication authentication
    );

    /**
     * Queries credit awards with pagination and filtering across company, campaign, user, or status.
     */
    Page<ReferralCreditAwardDetailDto> listCreditAwards(
            CreditAwardFilterRequest filter,
            Pageable pageable,
            Authentication authentication
    );
}

