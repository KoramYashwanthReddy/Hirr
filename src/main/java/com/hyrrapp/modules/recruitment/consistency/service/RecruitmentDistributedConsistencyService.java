package com.hyrrapp.modules.recruitment.consistency.service;

import com.hyrrapp.modules.recruitment.consistency.dto.*;

import java.util.List;

/**
 * Service contract for distributed workflow consistency, cross-boundary reconciliation,
 * and authorized compensating actions (Module 31).
 */
public interface RecruitmentDistributedConsistencyService {

    /**
     * Reconciles a single JobOffer acceptance against downstream PreHireWorkflow staging.
     */
    ReconciliationDiscrepancyDto reconcileOfferAcceptance(Long companyId, Long offerId, String operator);

    /**
     * Reconciles a single FinalHiringConfirmation against target JobApplication status.
     */
    ReconciliationDiscrepancyDto reconcileFinalHiring(Long companyId, Long confirmationId, String operator);

    /**
     * Reconciles a scheduled Interview against external calendar synchronization records.
     */
    ReconciliationDiscrepancyDto reconcileInterviewCalendarSync(Long companyId, Long interviewId, String operator);

    /**
     * Executes a full automated reconciliation sweep across all three real recruitment workflows.
     */
    ReconciliationSummaryDto executeReconciliationSweep(Long companyId, String operator);

    /**
     * Executes an authorized compensating action for an interview cancellation.
     */
    CompensationResultDto compensateInterviewCancellation(Long companyId, Long interviewId, String reason, String operator);

    /**
     * Executes an authorized compensating action for pre-acceptance offer retraction.
     */
    CompensationResultDto compensateOfferRetraction(Long companyId, Long offerId, String reason, String operator);

    /**
     * Reports health telemetry across distributed recruitment workflows and sagas.
     */
    DistributedWorkflowHealthDto getWorkflowHealth(Long companyId);

    /**
     * Retrieves recent reconciliation log entries for a company.
     */
    List<ReconciliationDiscrepancyDto> getRecentDiscrepancies(Long companyId);
}

