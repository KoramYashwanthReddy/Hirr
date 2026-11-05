package com.hyrrapp.search.eligibility;

import com.hyrrapp.search.security.SearchPrincipal;

/**
 * Service contract for candidate qualification, experience, and eligibility matching (Module 67).
 */
public interface CandidateEligibilityService {

    /**
     * Evaluates eligibility for a single candidate against a job requisition.
     */
    CandidateEligibilityResponseDto evaluateCandidateEligibility(CandidateEligibilityRequest request, SearchPrincipal principal);

    /**
     * Batch evaluates multiple candidates against a target job requisition.
     */
    BatchCandidateEligibilityResponseDto evaluateBatchEligibility(BatchCandidateEligibilityRequest request, SearchPrincipal principal);

    /**
     * Produces a unified multi-dimensional evaluation combining Module 66 skill matching
     * and Module 67 qualification and eligibility matching.
     */
    CombinedCandidateEvaluationResponseDto evaluateCombined(CandidateEligibilityRequest request, SearchPrincipal principal);
}

