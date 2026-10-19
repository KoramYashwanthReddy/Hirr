package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.PeopleRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.PeopleRecommendationRequest;
import org.springframework.data.domain.Pageable;

/**
 * Service contract delivering personalized professional people, recruiter, and connection
 * recommendations based on career interests, skills, roles, and network signals.
 */
public interface PeopleRecommendationService {

    /**
     * Resolves paginated, personalized people recommendations for the authenticated caller.
     */
    PageResponse<PeopleRecommendationDto> getRecommendedPeople(UserPrincipal principal, Pageable pageable);

    /**
     * Resolves paginated, personalized people recommendations applying query and filter criteria.
     */
    PageResponse<PeopleRecommendationDto> getRecommendedPeople(
            UserPrincipal principal,
            PeopleRecommendationRequest request,
            Pageable pageable);
}
