package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CandidateNextActionDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;

import java.util.List;

/**
 * Unified Next-Best-Action Engine contract for HirrApp (Module 31).
 * Coordinates deterministic, permission-aware next-best actions for both
 * candidates and authorized recruitment teams with subscription entitlement verification.
 */
public interface NextBestActionEngine {

    /**
     * Retrieves prioritized next-best actions for the authenticated candidate.
     */
    List<CandidateNextActionDto> getCandidateNextActions(UserPrincipal principal);

    /**
     * Retrieves prioritized hiring actions for recruiters with Module 30 subscription policy evaluation.
     */
    PageResponse<HiringActionRecommendationDto> getRecruiterNextActions(
            UserPrincipal principal,
            HiringActionFilterRequest filter
    );
}

