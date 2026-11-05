package com.hyrrapp.search.skillmatching;

import com.hyrrapp.search.security.SearchPrincipal;

import java.util.List;

/**
 * Service contract for Module 66: Recruitment-Specific Skill Matching Engine.
 */
public interface RecruitmentSkillMatchingService {

    /**
     * Evaluates deterministic skill matching between an authorized job and candidate profile.
     */
    SkillMatchResponseDto evaluateMatch(SkillMatchRequest request, SearchPrincipal principal);

    /**
     * Evaluates skill matching for a job against multiple candidate profiles and returns them ranked by composite score.
     */
    BatchSkillMatchResponseDto evaluateBatch(BatchSkillMatchRequest request, SearchPrincipal principal);

    /**
     * Retrieves the server-governed canonical skill synonym registry.
     */
    List<SkillSynonymEntryDto> getSynonymRegistry();
}
