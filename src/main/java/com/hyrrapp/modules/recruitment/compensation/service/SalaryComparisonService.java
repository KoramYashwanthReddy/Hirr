package com.hyrrapp.modules.recruitment.compensation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.compensation.dto.*;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SalaryComparisonService {

    /**
     * Retrieves canonical advertised compensation breakdown and normalization for a job posting.
     */
    AdvertisedSalaryDetailDto getAdvertisedSalary(Long jobId);

    /**
     * Retrieves canonical offer compensation breakdown and normalization for an authorized candidate offer.
     */
    OfferCompensationDetailDto getCandidateOfferCompensation(Long offerId, String candidateEmail);

    /**
     * Dynamically generates a side-by-side compensation comparison matrix for specified job and offer references.
     */
    CompensationComparisonMatrixDto compareCompensation(List<ComparisonItemReference> items, String comparisonTitle, String notes, String candidateEmail);

    /**
     * Persists a saved comparison workspace for the authenticated candidate.
     */
    SavedComparisonResponseDto saveComparison(SavedComparisonRequest request, String candidateEmail);

    /**
     * Lists all saved comparisons for the authenticated candidate.
     */
    PageResponse<SavedComparisonResponseDto> getSavedComparisons(String candidateEmail, Pageable pageable);

    /**
     * Retrieves a single saved comparison workspace and dynamically resolves current canonical terms.
     */
    SavedComparisonResponseDto getSavedComparison(Long id, String candidateEmail);

    /**
     * Updates an existing saved comparison workspace.
     */
    SavedComparisonResponseDto updateSavedComparison(Long id, SavedComparisonRequest request, String candidateEmail);

    /**
     * Deletes a saved comparison workspace owned by the candidate.
     */
    void deleteSavedComparison(Long id, String candidateEmail);
}

