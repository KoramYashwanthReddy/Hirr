package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.response.CandidateDiscoveryContextDto;
import org.springframework.data.domain.Pageable;

/**
 * Service contract for Personalized Candidate Discovery & Recommendation Engine (Module 17).
 * Enables authorized company recruiters, hiring managers, and company administrators to discover,
 * filter, rank, and manage suitable candidates for their active job requisitions.
 */
public interface CandidateDiscoveryService {

    /**
     * Discovers and ranks eligible candidates based on job compatibility, skills, experience,
     * work arrangements, and recruiter discovery filters.
     *
     * @param principal authenticated recruiter, hiring manager, or company admin
     * @param filter    multi-factor candidate discovery filter request
     * @param pageable  pagination and offset specification
     * @return paginated, sorted list of candidate recommendations
     */
    PageResponse<CandidateRecommendationDto> discoverCandidates(
            UserPrincipal principal,
            CandidateDiscoveryFilterRequest filter,
            Pageable pageable
    );

    /**
     * Retrieves an in-depth candidate recommendation and compatibility breakdown for a specific candidate.
     *
     * @param principal   authenticated recruiter
     * @param candidateId target candidate user ID
     * @param jobId       optional target job ID
     * @return detailed candidate recommendation DTO
     */
    CandidateRecommendationDto getCandidateDetail(
            UserPrincipal principal,
            Long candidateId,
            Long jobId
    );

    /**
     * Resolves the recruiter's active company context and available job requisitions for discovery dropdowns.
     *
     * @param principal authenticated recruiter
     * @return discovery context DTO with company metadata and active job requisitions
     */
    CandidateDiscoveryContextDto getDiscoveryContext(UserPrincipal principal);

    /**
     * Dismisses a candidate recommendation for the recruiter, suppressing them from discovery feeds.
     *
     * @param principal   authenticated recruiter
     * @param candidateId candidate user ID to dismiss
     * @param request     dismissal reason and optional notes
     */
    void dismissCandidate(
            UserPrincipal principal,
            Long candidateId,
            CandidateDismissalRequest request
    );

    /**
     * Reverts a prior candidate recommendation dismissal.
     *
     * @param principal   authenticated recruiter
     * @param candidateId candidate user ID to un-dismiss
     */
    void undoDismissCandidate(
            UserPrincipal principal,
            Long candidateId
    );

    /**
     * Saves or bookmarks a candidate recommendation for future review and shortlisting.
     *
     * @param principal   authenticated recruiter
     * @param candidateId candidate user ID to save
     * @param jobId       optional job ID requisition context
     */
    void saveCandidate(
            UserPrincipal principal,
            Long candidateId,
            Long jobId
    );

    /**
     * Removes a saved or bookmarked candidate recommendation.
     *
     * @param principal   authenticated recruiter
     * @param candidateId candidate user ID to remove
     */
    void unsaveCandidate(
            UserPrincipal principal,
            Long candidateId
    );

    /**
     * Retrieves the paginated collection of candidates saved/shortlisted by the authenticated recruiter.
     *
     * @param principal authenticated recruiter
     * @param pageable  pagination specification
     * @return paginated saved candidates
     */
    PageResponse<CandidateRecommendationDto> getSavedCandidates(
            UserPrincipal principal,
            Pageable pageable
    );
}
