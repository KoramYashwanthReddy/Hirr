package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service managing the lifecycle of issued Hirr Credits: pending allocations,
 * retention maturation, policy expiration, and availability management (Module 63).
 */
public interface HirrCreditLifecycleService {

    /**
     * Matures a single pending credit award when its retention window has concluded.
     */
    CreditAwardLifecycleDetailDto matureSingleAward(
            String creditAwardReference,
            CreditMaturationRequest request,
            Authentication authentication
    );

    /**
     * Expires an available credit award when its expiration validity window has concluded.
     */
    CreditAwardLifecycleDetailDto expireSingleAward(
            String creditAwardReference,
            CreditExpirationRequest request,
            Authentication authentication
    );

    /**
     * Executes a bounded batch maturation sweep across pending credit awards.
     */
    CreditMaturationSweepResultDto executeMaturationSweep(
            CreditLifecycleSweepRequest request,
            Authentication authentication
    );

    /**
     * Executes a bounded batch expiration sweep across available credit awards.
     */
    CreditExpirationSweepResultDto executeExpirationSweep(
            CreditLifecycleSweepRequest request,
            Authentication authentication
    );

    /**
     * Retrieves paginated pending credit awards with retention timeline details.
     */
    Page<CreditAwardLifecycleDetailDto> getPendingAwards(
            Long companyId,
            Long referrerUserId,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves paginated expired credit awards with expiration timeline details.
     */
    Page<CreditAwardLifecycleDetailDto> getExpiredAwards(
            Long companyId,
            Long referrerUserId,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves lifecycle diagnostic metrics and audit summary.
     */
    CreditLifecycleAuditSummaryDto getLifecycleAuditSummary(
            Long companyId,
            Authentication authentication
    );

    /**
     * Inspects and repairs lifecycle inconsistency between award state and wallet/ledger.
     */
    CreditAwardLifecycleDetailDto reconcileInconsistentLifecycle(
            String creditAwardReference,
            Authentication authentication
    );
}

