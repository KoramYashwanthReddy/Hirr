package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.BillingTrialHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface SubscriptionTrialService {

    /**
     * Evaluates trial eligibility for the authenticated user/company on the specified plan.
     */
    TrialEligibilityDto evaluateEligibility(Long planId, Authentication auth);

    /**
     * Starts an eligible trial with atomic check-and-insert duplicate prevention.
     */
    TrialStatusDto startTrial(StartTrialRequest request, Authentication auth);

    /**
     * Retrieves the current trial status for the authenticated user or company.
     */
    TrialStatusDto getCurrentTrialStatus(Authentication auth);

    /**
     * Retrieves trial status for a specific subscription after verifying tenant access.
     */
    TrialStatusDto getTrialStatus(Long subscriptionId, Authentication auth);

    /**
     * Converts a trial to a paid subscription with verified payment confirmation.
     */
    TrialConversionResultDto convertTrialToPaid(ConvertTrialRequest request, Authentication auth);

    /**
     * Cancels an active trial before expiration.
     */
    TrialStatusDto cancelTrial(Long subscriptionId, Authentication auth);

    /**
     * Scans and expires trials that have exceeded their trial boundary (idempotent, safe to retry).
     */
    int processExpiredTrials();

    /**
     * Retrieves trial history across the platform (SuperAdmin).
     */
    Page<BillingTrialHistoryEntity> getTrialHistory(Pageable pageable);
}
