package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SimilarJobDto;
import org.springframework.data.domain.Pageable;

/**
 * Service contract for Module 12: Similar Jobs & Alternative Opportunity Recommendation Engine.
 * Supports two distinct recommendation modes:
 * Mode A: Similar Jobs (Item-to-Item content similarity)
 * Mode B: Alternative Opportunities (Personalized intent recovery when a job is unavailable,
 * closed, dismissed, applied to, or mismatched)
 */
public interface SimilarJobRecommendationService {

    /**
     * Mode A: Content-based job-to-job similarity matching anchored on the reference job.
     * Evaluates skills overlap (30%), title/role similarity (20%), experience/seniority (15%),
     * department/category (10%), location/work mode (10%), employment type (5%), salary range (5%),
     * and company context (5%).
     *
     * @param jobId Reference job ID
     * @param principal Optional authenticated user principal (to exclude active dismissals/suppressed jobs)
     * @param pageable Pagination configuration
     * @return Paginated SimilarJobDto results
     */
    PageResponse<SimilarJobDto> getSimilarJobs(Long jobId, UserPrincipal principal, Pageable pageable);

    /**
     * Mode B: Candidate-personalized intent recovery and alternative opportunity engine.
     * Evaluates candidate skills, career level, user job preferences, and preserves original
     * opportunity intent while relaxing unfeasible constraints.
     *
     * @param jobId Optional reference job ID
     * @param reason Trigger reason (e.g., CLOSED, EXPERIENCE_MISMATCH, LOCATION_MISMATCH, ALREADY_APPLIED, NOT_INTERESTED)
     * @param principal Authenticated user principal (required, non-admin)
     * @param pageable Pagination configuration
     * @return Paginated JobRecommendationDto results
     */
    PageResponse<JobRecommendationDto> getAlternativeOpportunities(Long jobId, String reason, UserPrincipal principal, Pageable pageable);
}
