package com.hyrrapp.modules.billing.enforcement.service;

import com.hyrrapp.modules.billing.enforcement.dto.*;

public interface RecruitmentEntitlementEnforcementService {

    /**
     * Evaluates whether a company is entitled to a specific recruitment feature and (if metered)
     * has sufficient quota units remaining, without making any reservation.
     */
    EnforcementDecisionDto checkEntitlement(Long companyId, String featureKey, Long requestedUnits, String correlationId);

    /**
     * Concurrency-safe atomic quota reservation with idempotency checking.
     */
    QuotaReservationResult reserveQuota(QuotaReservationRequest request);

    /**
     * Finalizes and commits an active reservation into the durable recruitment usage ledger.
     */
    QuotaReservationResult commitReservation(QuotaCommitRequest request);

    /**
     * Releases an active reservation back to available quota.
     */
    QuotaReservationResult releaseReservation(QuotaReleaseRequest request);

    /**
     * Retrieves the complete recruitment feature usage and quota summary for a company.
     */
    RecruitmentUsageSummaryDto getCompanyUsageSummary(Long companyId);

    /**
     * Background/scheduled task to expire stale reservations and restore reserved capacity.
     * @return count of reservations expired
     */
    int reconcileExpiredReservations();

    /**
     * Invalidates any cached usage/counters in Redis for the company.
     */
    void invalidateUsageCache(Long companyId);
}

