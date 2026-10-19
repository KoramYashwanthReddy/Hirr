package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.TalentPoolCandidateDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolSummaryDto;
import com.hyrrapp.modules.recommendation.dto.request.TalentPoolFilterRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Service contract for Talent Pool Recommendations & Discovery (Module 18).
 * Enables authorized recruiters to explore dynamic talent cohorts based on job requirements,
 * technical archetypes, reference candidates, and customized hiring criteria.
 */
public interface TalentPoolRecommendationService {

    /**
     * Retrieves active talent pool archetypes with live candidate counts and readiness metrics.
     *
     * @param principal authenticated recruiter
     * @return list of available talent pool summaries
     */
    List<TalentPoolSummaryDto> getTalentPools(UserPrincipal principal);

    /**
     * Retrieves detailed metadata and metrics for a specific talent pool.
     *
     * @param principal authenticated recruiter
     * @param poolId    talent pool identifier
     * @return talent pool summary DTO
     */
    TalentPoolSummaryDto getTalentPoolDetail(UserPrincipal principal, String poolId);

    /**
     * Discovers and ranks candidate members within a talent pool matching structured filters.
     *
     * @param principal authenticated recruiter
     * @param filter    talent pool filter criteria (poolId, jobId, referenceCandidateId, skills, etc.)
     * @param pageable  pagination specification
     * @return paginated, ranked candidate pool results
     */
    PageResponse<TalentPoolCandidateDto> discoverTalentPoolCandidates(
            UserPrincipal principal,
            TalentPoolFilterRequest filter,
            Pageable pageable
    );
}
