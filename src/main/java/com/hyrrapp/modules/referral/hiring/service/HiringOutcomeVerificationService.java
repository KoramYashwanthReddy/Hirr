package com.hyrrapp.modules.referral.hiring.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.hiring.dto.*;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Service contract for Module 34: Verified Hiring, Offer Acceptance & Joining Confirmation.
 */
public interface HiringOutcomeVerificationService {

    /**
     * Verifies that a valid, authoritative referral candidate's employment offer has been accepted.
     */
    HiringVerificationDto verifyHiringOutcome(Long applicationId, VerifyHiringRequest request, UserPrincipal principal);

    /**
     * Confirms that a verified candidate has joined employment (Day 1 check-in).
     * Transitions referral lifecycle to COMPLETED and evaluates CANDIDATE_HIRED reward.
     */
    JoiningConfirmationDto confirmJoining(Long applicationId, ConfirmJoiningRequest request, UserPrincipal principal);

    /**
     * Revokes a previously recorded joining confirmation (e.g. no-show, false confirmation)
     * and revokes downstream reward eligibilities.
     */
    JoiningConfirmationDto revokeJoiningConfirmation(Long confirmationId, RevokeJoiningRequest request, UserPrincipal principal);

    /**
     * Retrieves the latest active hiring verification record for an application.
     */
    HiringVerificationDto getVerificationByApplicationId(Long applicationId, UserPrincipal principal);

    /**
     * Retrieves the latest joining confirmation record for an application.
     */
    JoiningConfirmationDto getJoiningConfirmationByApplicationId(Long applicationId, UserPrincipal principal);

    /**
     * Retrieves all hiring reward eligibility decisions associated with an application.
     */
    List<HiringRewardEligibilityDto> getRewardEligibilitiesByApplicationId(Long applicationId, UserPrincipal principal);

    /**
     * Retrieves all hiring reward eligibility decisions for a referral submission.
     */
    List<HiringRewardEligibilityDto> getRewardEligibilitiesBySubmissionId(Long referralSubmissionId, UserPrincipal principal);

    /**
     * Returns an auditable explanation checklist detailing why a candidate qualified or was disqualified for a hiring reward.
     */
    HiringDecisionExplanationDto getHiringDecisionExplanation(Long eligibilityId, UserPrincipal principal);

    /**
     * Evaluates hiring micro-reward eligibility for an application and milestone (OFFER_ACCEPTED or CANDIDATE_HIRED).
     */
    HiringRewardEligibilityDto evaluateHiringRewardMilestone(
            Long applicationId,
            HiringRewardMilestone milestone,
            Long verificationId,
            Long joiningConfirmationId,
            String sourceEventId,
            String correlationId,
            String idempotencyKey);

    /**
     * Resolves a pending review hiring reward eligibility decision (Admin operation).
     */
    HiringRewardEligibilityDto resolvePendingRewardEligibility(Long eligibilityId, ResolveHiringRewardRequest request, UserPrincipal principal);

    /**
     * Lists all pending review hiring reward decisions for a company.
     */
    Page<HiringRewardEligibilityDto> getPendingRewardEligibilities(Long companyId, Pageable pageable, UserPrincipal principal);
}

