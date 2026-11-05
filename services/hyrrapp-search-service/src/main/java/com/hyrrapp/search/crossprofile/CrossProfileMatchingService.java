package com.hyrrapp.search.crossprofile;

import com.hyrrapp.search.security.SearchPrincipal;

import java.util.List;

/**
 * Service interface for Cross-Profile Skill and Competency Matching (Module 69).
 */
public interface CrossProfileMatchingService {

    /**
     * Compares multiple authorized candidate profiles to identify shared, unique, and complementary skills.
     */
    CrossProfileComparisonResponseDto compareProfiles(
            CrossProfileComparisonRequest request,
            SearchPrincipal principal
    );

    /**
     * Compares multiple candidate profiles against a specific job requisition's requirements.
     */
    CandidateJobComparisonResponseDto compareAgainstJob(
            CandidateJobComparisonRequest request,
            SearchPrincipal principal
    );

    /**
     * Retrieves the server-governed competency framework and skill mappings.
     */
    List<CompetencyDefinitionDto> getCompetencyFramework();
}

