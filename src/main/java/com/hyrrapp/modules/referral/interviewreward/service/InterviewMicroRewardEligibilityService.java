package com.hyrrapp.modules.referral.interviewreward.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.interviewreward.dto.*;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface InterviewMicroRewardEligibilityService {

    /**
     * Evaluates interview milestone against referral attribution, campaign rules, and fraud restrictions.
     * Idempotent and concurrency-safe.
     */
    InterviewRewardEligibilityDto evaluateInterviewMilestone(
            Long interviewId,
            InterviewRewardMilestone milestone,
            String sourceEventId,
            String correlationId,
            String idempotencyKey);

    /**
     * Retrieves reward eligibility records for an interview.
     */
    InterviewRewardEligibilityDto getEligibilityForInterview(Long interviewId, UserPrincipal principal);

    /**
     * Retrieves all reward eligibility records associated with a job application.
     */
    List<InterviewRewardEligibilityDto> getEligibilitiesForApplication(Long applicationId, UserPrincipal principal);

    /**
     * Retrieves all reward eligibility records associated with a referral submission.
     */
    List<InterviewRewardEligibilityDto> getEligibilitiesForReferral(Long referralSubmissionId, UserPrincipal principal);

    /**
     * Retrieves a single eligibility record by ID.
     */
    InterviewRewardEligibilityDto getEligibilityById(Long eligibilityId, UserPrincipal principal);

    /**
     * Retrieves an explainable decision breakdown with transparent checklist items.
     */
    InterviewRewardDecisionExplanationDto getDecisionExplanation(Long eligibilityId, UserPrincipal principal);

    /**
     * Re-evaluates an existing eligibility decision following an interview correction or update.
     */
    InterviewRewardEligibilityDto reevaluateEligibility(Long eligibilityId, UserPrincipal principal);

    /**
     * Resolves an eligibility record in REQUIRES_REVIEW status (administrative action).
     */
    InterviewRewardEligibilityDto resolvePendingEligibility(Long eligibilityId, ResolveInterviewRewardRequest request, UserPrincipal principal);

    /**
     * Lists all pending manual-review eligibility cases for a tenant company.
     */
    Page<InterviewRewardEligibilityDto> listPendingReview(Long companyId, Pageable pageable, UserPrincipal principal);
}

