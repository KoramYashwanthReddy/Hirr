package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Authoritative service for Module 70 — Credit Redemption Failure Recovery, Idempotency & Reconciliation.
 *
 * Centralizes:
 * - Cross-workflow redemption operation tracking and state-machine enforcement (Modules 66–69)
 * - Evidence-driven failure recovery (Scenarios A–G) with bounded retry and backoff policies
 * - Cross-system reconciliation across wallets, ledger, reservations, entitlements, resume jobs, and recruitment campaigns
 * - Idempotent detection vs. safe auto-repair vs. authorized manual resolution
 */
public interface HirrCreditRedemptionRecoveryAndReconciliationService {

    /**
     * Inspects and synchronizes the authoritative recovery state of any credit redemption operation
     * across Modules 66–69 by its operation reference (e.g. CSRED-*, CARED-*, RCROP-*, RFCRED-*).
     */
    CreditRedemptionRecoveryCaseDto getOrSynchronizeRecoveryCase(
            String operationReference,
            Authentication authentication
    );

    /**
     * Retrieves a tracked recovery case by its case reference (e.g. CREC-*).
     */
    CreditRedemptionRecoveryCaseDto getRecoveryCaseByReference(
            String caseReference,
            Authentication authentication
    );

    /**
     * Executes an evidence-driven recovery or safe retry for a redemption operation across Modules 66–69.
     * Prevents duplicate credit deductions, duplicate business activations, and illegal state transitions.
     */
    CreditRedemptionRecoveryCaseDto recoverRedemptionOperation(
            String operationReference,
            Authentication authentication
    );

    /**
     * Lists paginated recovery cases for an authorized company, individual user, or platform administrator.
     */
    Page<CreditRedemptionRecoveryCaseDto> listRecoveryCases(
            Long companyId,
            CreditRedemptionRecoveryState stateFilter,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Processes a bounded batch of due recovery cases (scheduled or on-demand worker entrypoint).
     */
    int processDueRecoveryCasesBatch(
            Integer batchSize,
            Authentication authentication
    );

    /**
     * Executes an idempotent cross-system reconciliation run across wallets, ledger transactions,
     * reservations, subscription/add-on entitlements, resume operations, and recruitment promotions.
     */
    CreditReconciliationRunResultDto executeReconciliationRun(
            ExecuteCreditReconciliationRequest request,
            Authentication authentication
    );

    /**
     * Retrieves a reconciliation run and its findings by run reference.
     */
    CreditReconciliationRunResultDto getReconciliationRun(
            String runReference,
            Authentication authentication
    );

    /**
     * Lists paginated reconciliation runs.
     */
    Page<CreditReconciliationRunResultDto> listReconciliationRuns(
            Long companyId,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Lists paginated reconciliation findings filtered by company, category, and resolution status.
     */
    Page<CreditReconciliationFindingDto> listReconciliationFindings(
            Long companyId,
            CreditReconciliationCategory categoryFilter,
            CreditReconciliationFindingStatus statusFilter,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Resolves an open or manual-review reconciliation finding through an authorized corrective workflow.
     */
    CreditReconciliationFindingDto resolveReconciliationFinding(
            String findingReference,
            ResolveCreditReconciliationFindingRequest request,
            Authentication authentication
    );

    /**
     * Returns an operational observability summary of recovery cases, reconciliation findings, and recent runs.
     */
    CreditRecoveryOperationalSummaryDto getOperationalSummary(
            Long companyId,
            Authentication authentication
    );
}

