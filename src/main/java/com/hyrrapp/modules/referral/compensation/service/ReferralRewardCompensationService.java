package com.hyrrapp.modules.referral.compensation.service;

import com.hyrrapp.modules.referral.compensation.dto.*;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface ReferralRewardCompensationService {

    /**
     * Dry-run evaluate the financial impact of a candidate early termination or disqualification.
     */
    CompensationDecisionResultDto evaluateFinancialImpact(
            Long companyId,
            EvaluateCompensationImpactRequest request,
            Authentication authentication
    );

    /**
     * Authoritative processing of an early termination compensation, invalidating reward eligibility,
     * posting immutable compensating ledger journals, and restoring campaign budget.
     */
    CompensationDecisionResultDto processEarlyTerminationCompensation(
            Long companyId,
            ProcessEarlyTerminationCompensationRequest request,
            Authentication authentication
    );

    /**
     * Batch processes verified pending early terminations.
     */
    BatchCompensationExecutionSummaryDto processBatchVerifiedEarlyTerminations(int limit, Authentication authentication);

    /**
     * Retrieve compensation record by its unique reference.
     */
    CompensationDecisionResultDto getCompensationRecordByReference(
            Long companyId,
            String compensationReference,
            Authentication authentication
    );

    /**
     * Retrieve compensation record by payable ID.
     */
    CompensationDecisionResultDto getCompensationRecordByPayableId(
            Long companyId,
            Long payableId,
            Authentication authentication
    );

    /**
     * Search compensation records by status with tenant isolation.
     */
    Page<CompensationDecisionResultDto> searchCompensationRecords(
            Long companyId,
            TerminationCompensationStatus status,
            Pageable pageable,
            Authentication authentication
    );
}

