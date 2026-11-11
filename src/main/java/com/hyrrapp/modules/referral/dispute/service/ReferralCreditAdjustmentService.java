package com.hyrrapp.modules.referral.dispute.service;

import com.hyrrapp.modules.referral.dispute.dto.*;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service for authorized credit adjustments originating from resolved referral disputes (Module 87).
 * Interacts with HirrCreditLedgerService in an atomic, idempotent manner without altering immutable history.
 */
public interface ReferralCreditAdjustmentService {

    /**
     * Creates an adjustment request linked to a dispute.
     */
    CreditAdjustmentDto requestAdjustment(
            String disputeReference,
            CreateCreditAdjustmentRequest request,
            Authentication authentication
    );

    /**
     * Authorizes a credit adjustment request.
     */
    CreditAdjustmentDto authorizeAdjustment(
            String adjustmentReference,
            AuthorizeAdjustmentRequest request,
            Authentication authentication
    );

    /**
     * Executes an authorized credit adjustment via HirrCreditLedgerService.
     * Enforces idempotency, wallet validation, atomic state transition, and audit trail.
     */
    CreditAdjustmentDto executeAdjustment(
            String adjustmentReference,
            ExecuteAdjustmentRequest request,
            Authentication authentication
    );

    /**
     * Cancels an adjustment request before execution.
     */
    CreditAdjustmentDto cancelAdjustment(
            String adjustmentReference,
            String cancellationReason,
            Authentication authentication
    );

    /**
     * Retrieves adjustment details by reference.
     */
    CreditAdjustmentDto getAdjustmentByReference(
            String adjustmentReference,
            Authentication authentication
    );

    /**
     * Retrieves all adjustments linked to a dispute.
     */
    List<CreditAdjustmentDto> getAdjustmentsForDispute(
            String disputeReference,
            Authentication authentication
    );
}

