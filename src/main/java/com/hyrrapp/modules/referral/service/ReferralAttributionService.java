package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Enterprise Service for HirrApp Module 16:
 * Referral Attribution Persistence & First-Touch Attribution Engine.
 *
 * Implements the core invariant:
 * "Once a valid first-touch attribution has been established for a defined attribution scope,
 * later referral-link visits must not silently replace the original credited referrer."
 */
public interface ReferralAttributionService {

    /**
     * Resolves a public referral link for visitor landing or redirection.
     */
    PublicReferralTokenResolutionDto resolveLandingToken(String tokenValue);

    /**
     * Establishes first-touch referral attribution atomically.
     * Enforces token validation, anti-self-referral, scope bounds, and the core first-touch invariant.
     */
    AttributionEstablishmentResultDto establishAttribution(
            Authentication authentication,
            EstablishAttributionRequest request
    );

    /**
     * Associates an established attribution with a newly submitted job application.
     */
    ReferralAttributionDto associateApplication(
            Long candidateUserId,
            Long companyId,
            Long jobId,
            Long applicationId,
            String referralToken
    );

    /**
     * Retrieves attribution history for the authenticated candidate.
     */
    List<CandidateAttributionSummaryDto> getMyAttributions(Authentication authentication);

    /**
     * Retrieves tenant-scoped attributions for recruiters and administrators.
     */
    List<ReferralAttributionDto> getCompanyAttributions(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId,
            Long candidateUserId,
            AttributionStatus status
    );

    /**
     * Retrieves a single attribution record by ID.
     */
    ReferralAttributionDto getAttributionById(
            Authentication authentication,
            Long companyId,
            Long attributionId
    );
}

