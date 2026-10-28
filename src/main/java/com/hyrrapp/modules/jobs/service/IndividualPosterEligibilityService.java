package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.dto.AdminPosterDecisionRequest;
import com.hyrrapp.modules.jobs.dto.PosterEligibilityDto;
import com.hyrrapp.modules.jobs.dto.PosterVerificationRequest;
import com.hyrrapp.modules.jobs.dto.PosterVerificationResponse;
import org.springframework.data.domain.Pageable;

public interface IndividualPosterEligibilityService {

    /**
     * Retrieves authoritative eligibility and verification status for an individual user,
     * including quota metrics, current state, and permitted actions.
     */
    PosterEligibilityDto getEligibility(Long userId, String email);

    /**
     * Submits an individual job poster verification request.
     */
    PosterVerificationResponse submitVerificationRequest(Long userId, String email, PosterVerificationRequest request);

    /**
     * Retrieves the current user's verification record details.
     */
    PosterVerificationResponse getVerificationDetails(Long userId);

    /**
     * Enforces individual job poster eligibility for a requested action (e.g. CREATE_DRAFT, PUBLISH_JOB, SCHEDULE_JOB).
     * Throws BadRequestException or UnauthorizedException if the user is ineligible.
     */
    void enforcePostingEligibility(Long userId, String action);

    /**
     * Checks if the user is currently verified and eligible to publish or schedule jobs.
     */
    boolean isEligibleToPublish(Long userId);

    /**
     * Checks if the user is eligible to create or edit drafts.
     */
    boolean isEligibleToDraft(Long userId);

    /**
     * Retrieves paginated verification requests for administrator review.
     */
    PageResponse<PosterVerificationResponse> getVerificationQueue(String status, Pageable pageable);

    /**
     * Reviews a pending verification request (APPROVE, REJECT, SUSPEND, REINSTATE, REVOKE).
     */
    PosterVerificationResponse reviewVerification(Long verificationId, AdminPosterDecisionRequest request, Long adminUserId, String adminEmail);

    /**
     * Suspends posting privileges for an individual poster.
     */
    PosterVerificationResponse suspendPoster(Long targetUserId, String reason, Long adminUserId, String adminEmail);

    /**
     * Reinstates posting privileges for an individual poster.
     */
    PosterVerificationResponse reinstatePoster(Long targetUserId, Long adminUserId, String adminEmail);

    /**
     * Permanently revokes posting privileges for an individual poster.
     */
    PosterVerificationResponse revokePoster(Long targetUserId, String reason, Long adminUserId, String adminEmail);
}
