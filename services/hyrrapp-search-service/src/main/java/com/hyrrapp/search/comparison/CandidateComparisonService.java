package com.hyrrapp.search.comparison;

import com.hyrrapp.search.security.SearchPrincipal;

import java.util.List;

/**
 * Service interface for recruitment search result comparison, evaluation, and saved comparisons (Module 70).
 */
public interface CandidateComparisonService {

    /**
     * Evaluates a cohort of candidates against a common job requisition across 7 standardized dimensions.
     */
    CandidateComparisonEvaluationResponseDto evaluateComparison(
            CandidateComparisonEvaluationRequest request,
            SearchPrincipal principal
    );

    /**
     * Saves a candidate comparison snapshot for later retrieval within the tenant.
     */
    SavedCandidateComparisonDto saveComparison(
            SaveCandidateComparisonRequest request,
            SearchPrincipal principal
    );

    /**
     * Retrieves all saved comparisons for the current tenant/user.
     */
    List<SavedCandidateComparisonDto> getSavedComparisons(SearchPrincipal principal);

    /**
     * Retrieves a saved comparison by ID with tenant verification and reloaded live evaluations.
     */
    SavedCandidateComparisonDto getSavedComparisonById(Long id, SearchPrincipal principal);

    /**
     * Deletes a saved comparison snapshot by ID.
     */
    void deleteSavedComparison(Long id, SearchPrincipal principal);

    /**
     * Generates an RFC-4180 compliant CSV export of the side-by-side comparison matrix.
     */
    byte[] exportComparisonCsv(
            CandidateComparisonEvaluationRequest request,
            SearchPrincipal principal
    );
}

