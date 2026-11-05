package com.hyrrapp.search.matchexplanation;

import com.hyrrapp.search.security.SearchPrincipal;

/**
 * Service contract for Candidate Match Explanation and Evidence-Based Scoring (Module 68).
 */
public interface MatchExplanationService {

    /**
     * Evaluates candidate match explanation, dimensional breakdown, and evidence trail.
     */
    CandidateMatchExplanationResponseDto evaluateMatchExplanation(
            CandidateMatchExplanationRequest request,
            SearchPrincipal principal
    );

    /**
     * Batch evaluates match explanations for multiple candidates against a target job requisition.
     */
    BatchMatchExplanationResponseDto evaluateBatchMatchExplanation(
            BatchMatchExplanationRequest request,
            SearchPrincipal principal
    );

    /**
     * Compares 2 to 5 candidates side-by-side against a job requisition.
     */
    CandidateComparisonResponseDto compareCandidates(
            CandidateComparisonRequest request,
            SearchPrincipal principal
    );

    /**
     * Returns current active scoring configuration and dimension weights.
     */
    MatchScoringConfigDto getScoringConfig();

    /**
     * Updates scoring configuration and weights (admin only).
     */
    MatchScoringConfigDto updateScoringConfig(
            MatchScoringConfigDto updatedConfig,
            SearchPrincipal principal
    );
}

