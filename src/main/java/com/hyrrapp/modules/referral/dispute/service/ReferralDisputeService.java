package com.hyrrapp.modules.referral.dispute.service;

import com.hyrrapp.modules.referral.dispute.dto.*;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;

public interface ReferralDisputeService {

    /**
     * Submits a referral dispute on behalf of the authenticated referrer.
     */
    ReferralDisputeDetailDto submitDispute(
            CreateReferralDisputeRequest request,
            Authentication authentication
    );

    /**
     * Retrieves paginated disputes for the authenticated candidate/referrer.
     */
    Page<ReferralDisputeSummaryDto> getMyDisputes(
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves paginated disputes for the Super Admin / Global queue with filters.
     */
    Page<ReferralDisputeSummaryDto> searchSuperAdminQueue(
            DisputeStatus status,
            DisputeCategory category,
            Long companyId,
            Long assignedToUserId,
            String query,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves paginated disputes scoped to a company for Company Admins/Recruiters.
     */
    Page<ReferralDisputeSummaryDto> getCompanyDisputes(
            Long companyId,
            DisputeStatus status,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Retrieves detailed information of a dispute with authorization check.
     */
    ReferralDisputeDetailDto getDisputeDetail(
            String disputeReference,
            Authentication authentication
    );

    /**
     * Compiles an authoritative evidence dossier for investigating the dispute.
     */
    DisputeEvidenceDossierDto getDisputeEvidence(
            String disputeReference,
            Authentication authentication
    );

    /**
     * Assigns an investigator to a dispute.
     */
    ReferralDisputeDetailDto assignInvestigator(
            String disputeReference,
            AssignDisputeRequest request,
            Authentication authentication
    );

    /**
     * Updates dispute workflow status with transition validation.
     */
    ReferralDisputeDetailDto updateStatus(
            String disputeReference,
            UpdateDisputeStatusRequest request,
            Authentication authentication
    );

    /**
     * Requests additional information from the submitter.
     */
    ReferralDisputeDetailDto requestInformation(
            String disputeReference,
            RequestDisputeInformationRequest request,
            Authentication authentication
    );

    /**
     * Provides information from the submitter, moving dispute back to UNDER_REVIEW.
     */
    ReferralDisputeDetailDto provideInformation(
            String disputeReference,
            ProvideDisputeInformationRequest request,
            Authentication authentication
    );

    /**
     * Escalates a dispute to higher review authority.
     */
    ReferralDisputeDetailDto escalateDispute(
            String disputeReference,
            String notes,
            Authentication authentication
    );

    /**
     * Resolves a dispute with a formal outcome and rationale.
     * Note: Resolving a dispute is strictly separate from credit adjustment execution.
     */
    ReferralDisputeDetailDto resolveDispute(
            String disputeReference,
            ResolveDisputeRequest request,
            Authentication authentication
    );

    /**
     * Rejects a dispute with a formal rationale.
     */
    ReferralDisputeDetailDto rejectDispute(
            String disputeReference,
            String rationale,
            Authentication authentication
    );

    /**
     * Reopens a resolved or closed dispute.
     */
    ReferralDisputeDetailDto reopenDispute(
            String disputeReference,
            ReopenDisputeRequest request,
            Authentication authentication
    );

    /**
     * Submitter withdraws their own dispute.
     */
    ReferralDisputeDetailDto withdrawDispute(
            String disputeReference,
            WithdrawDisputeRequest request,
            Authentication authentication
    );

    /**
     * Closes a dispute after all actions are finalized.
     */
    ReferralDisputeDetailDto closeDispute(
            String disputeReference,
            String notes,
            Authentication authentication
    );

    /**
     * Retrieves global dispute metrics.
     */
    DisputeMetricsDto getDisputeMetrics(Authentication authentication);
}

