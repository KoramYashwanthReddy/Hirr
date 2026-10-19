package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest;
import org.springframework.data.domain.Pageable;

/**
 * Service contract delivering personalized job recommendations based on candidate preferences,
 * skills, activity, feedback, career intelligence, and match score thresholds.
 */
public interface JobRecommendationService {

    /**
     * Resolves paginated, personalized job recommendations for the authenticated caller.
     * Consumes UserRecommendationPreference, UserJobPreference, UserSkill, and dismissals.
     */
    PageResponse<JobRecommendationDto> getRecommendedJobs(UserPrincipal principal, Pageable pageable);

    /**
     * Resolves paginated, personalized job recommendations applying query and filter criteria.
     */
    PageResponse<JobRecommendationDto> getRecommendedJobs(UserPrincipal principal, JobRecommendationRequest request, Pageable pageable);
}
