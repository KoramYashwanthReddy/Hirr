package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditRefundRequestStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.List;

/**
 * Service governing Hirr Credits refunds, cancellation adjustments, spent-credit
 * award reversals, and separation-of-duties approval workflows (Module 71).
 */
public interface HirrCreditRefundAndReversalPolicyService {

    /**
     * Creates or versions a credit refund / cancellation / spent-credit reversal policy.
     */
    CreditRefundPolicyDto createOrUpdateRefundPolicy(
            CreateCreditRefundPolicyRequest request,
            Authentication authentication
    );

    /**
     * Lists active credit refund and reversal policies.
     */
    List<CreditRefundPolicyDto> listActiveRefundPolicies(Authentication authentication);

    /**
     * Evaluates refund, cancellation adjustment, or award reversal eligibility without mutating balances.
     */
    CreditRefundEligibilityDecisionDto evaluateRefundOrReversalEligibility(
            EvaluateCreditRefundEligibilityRequest request,
            Authentication authentication
    );

    /**
     * Submits an auditable credit refund, cancellation adjustment, reservation release,
     * or award reversal request. Executes immediately if eligible and below approval threshold,
     * or routes to PENDING_APPROVAL / MANUAL_REVIEW_REQUIRED as governed by policy.
     */
    CreditRefundRequestResultDto submitRefundOrReversalRequest(
            SubmitCreditRefundOrReversalRequest request,
            Authentication authentication
    );

    /**
     * Approves or rejects a pending refund or reversal request, enforcing separation of duties.
     */
    CreditRefundRequestResultDto reviewRefundOrReversalRequest(
            String requestReference,
            ApproveOrRejectCreditRefundRequest request,
            Authentication authentication
    );

    /**
     * Retries or recovers an interrupted APPROVED/FAILED refund or reversal request idempotently.
     */
    CreditRefundRequestResultDto retryInterruptedRefundRequest(
            String requestReference,
            String idempotencyKey,
            Authentication authentication
    );

    /**
     * Convenience integration for cancelling a credit-redeemed subscription,add-on,
     * resume operation, or recruitment campaign/featured listing and applying policy-driven credit adjustment.
     */
    CreditRefundRequestResultDto processRedemptionCancellationAdjustment(
            String operationReference,
            BigDecimal requestedRefundAmount,
            CreditReversalReasonType reasonType,
            String reasonNotes,
            String idempotencyKey,
            Authentication authentication
    );

    /**
     * Retrieves a refund/reversal request by its unique reference.
     */
    CreditRefundRequestResultDto getRefundRequestByReference(
            String requestReference,
            Authentication authentication
    );

    /**
     * Lists refund/reversal requests scoped by wallet, company, user, or status.
     */
    Page<CreditRefundRequestResultDto> listRefundRequests(
            Long accountPositionId,
            Long companyId,
            Long ownerUserId,
            CreditRefundRequestStatus status,
            Pageable pageable,
            Authentication authentication
    );
}

