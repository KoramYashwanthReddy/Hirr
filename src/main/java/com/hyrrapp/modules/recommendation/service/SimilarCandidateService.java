package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto;
import org.springframework.data.domain.Pageable;

/**
 * Service contract for Similar Candidate Recommendations (Module 18).
 * Enables authorized recruiters to discover professionals similar to a selected reference candidate
 * based on verified skills, career tenure, specialization, seniority, and qualifications.
 */
public interface SimilarCandidateService {

    /**
     * Retrieves ranked candidates professionally similar to the specified reference candidate.
     * Excludes the reference candidate, inactive users, administrative accounts, and private profiles.
     *
     * @param principal            authenticated recruiter or hiring manager
     * @param referenceCandidateId target reference candidate user ID
     * @param pageable             pagination parameters
     * @return paginated list of similar candidate recommendations with similarity breakdown and explanations
     */
    PageResponse<SimilarCandidateDto> getSimilarCandidates(
            UserPrincipal principal,
            Long referenceCandidateId,
            Pageable pageable
    );

    /**
     * Evaluates in-depth professional similarity comparison between two specific candidates.
     *
     * @param principal            authenticated recruiter
     * @param referenceCandidateId reference candidate user ID
     * @param targetCandidateId    target candidate user ID to compare against
     * @return pairwise similarity evaluation breakdown
     */
    SimilarCandidateDto compareCandidates(
            UserPrincipal principal,
            Long referenceCandidateId,
            Long targetCandidateId
    );
}
