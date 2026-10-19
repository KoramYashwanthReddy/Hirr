package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CompanyRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CompanyRecommendationRequest;
import org.springframework.data.domain.Pageable;

/**
 * Service contract delivering personalized company recommendations based on candidate
 * career interests, skills, job market alignment, company profile attributes, and behavioral signals.
 */
public interface CompanyRecommendationService {

    /**
     * Resolves paginated, personalized company recommendations for the authenticated caller.
     */
    PageResponse<CompanyRecommendationDto> getRecommendedCompanies(UserPrincipal principal, Pageable pageable);

    /**
     * Resolves paginated, personalized company recommendations applying query and filter criteria.
     */
    PageResponse<CompanyRecommendationDto> getRecommendedCompanies(
            UserPrincipal principal,
            CompanyRecommendationRequest request,
            Pageable pageable);
}
