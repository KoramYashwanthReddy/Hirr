package com.hyrrapp.modules.referral.outcome.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.outcome.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Service contract for Module 35: Candidate Rejection, Withdrawal, Cancellation & Early Termination Handling.
 */
public interface RecruitmentOutcomeManagementService {

    /**
     * Executes authorized recruiter or hiring manager application rejection.
     */
    RecruitmentOutcomeDto rejectApplication(Long applicationId, RejectApplicationOutcomeRequest request, UserPrincipal principal);

    /**
     * Executes authenticated candidate or authorized administrative application withdrawal.
     */
    RecruitmentOutcomeDto withdrawApplication(Long applicationId, WithdrawApplicationOutcomeRequest request, UserPrincipal principal);

    /**
     * Cancels an active recruitment interview with structured attribution.
     */
    RecruitmentOutcomeDto cancelInterview(Long applicationId, CancelInterviewOutcomeRequest request, UserPrincipal principal);

    /**
     * Records an authorized interview candidate no-show outcome.
     */
    RecruitmentOutcomeDto recordInterviewNoShow(Long applicationId, RecordInterviewNoShowRequest request, UserPrincipal principal);

    /**
     * Executes authorized employer offer withdrawal.
     */
    RecruitmentOutcomeDto withdrawOffer(Long applicationId, WithdrawOfferOutcomeRequest request, UserPrincipal principal);

    /**
     * Coordinates job closure / recruitment cancellation across active candidate applications in bounded batches.
     */
    List<RecruitmentOutcomeDto> cancelRecruitmentJob(Long jobId, CancelRecruitmentJobRequest request, UserPrincipal principal);

    /**
     * Records employment early termination after joining confirmation has occurred.
     */
    EarlyTerminationDto recordEarlyTermination(RecordEarlyTerminationRequest request, UserPrincipal principal);

    /**
     * Resolves pending early termination verification and reviews reward policy consequences.
     */
    EarlyTerminationDto resolveEarlyTermination(Long earlyTerminationId, ResolveEarlyTerminationRequest request, UserPrincipal principal);

    /**
     * Retrieves outcome history for a candidate job application.
     */
    List<RecruitmentOutcomeDto> getOutcomesByApplicationId(Long applicationId, UserPrincipal principal);

    /**
     * Retrieves outcome history associated with a referral submission.
     */
    List<RecruitmentOutcomeDto> getOutcomesBySubmissionId(Long referralSubmissionId, UserPrincipal principal);

    /**
     * Returns an auditable explanation checklist detailing why and how an outcome impacted referral eligibility.
     */
    ReferralOutcomePolicyExplanationDto getPolicyExplanation(Long outcomeId, UserPrincipal principal);

    /**
     * Retrieves pending early termination reviews for compliance and operations.
     */
    Page<EarlyTerminationDto> listPendingEarlyTerminations(Long companyId, Pageable pageable, UserPrincipal principal);
}

