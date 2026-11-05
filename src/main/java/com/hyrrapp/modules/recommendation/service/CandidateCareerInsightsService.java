package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.recommendation.dto.ApplicationNextStepDto;
import com.hyrrapp.modules.recommendation.dto.CandidateCareerInsightDto;
import com.hyrrapp.modules.recommendation.dto.CandidateNextActionDto;

import java.util.List;

/**
 * Service contract for generating explainable career insights and candidate next-best actions (Module 31).
 */
public interface CandidateCareerInsightsService {

    /**
     * Generates rule-based career insights derived from explicit candidate profile and recruitment data.
     */
    List<CandidateCareerInsightDto> generateCareerInsights(Long candidateId);

    /**
     * Generates prioritized next-best action recommendations for the authenticated candidate.
     */
    List<CandidateNextActionDto> getCandidateNextActions(Long candidateId);

    /**
     * Generates concrete next-step guidance for each of the candidate's active job applications.
     */
    List<ApplicationNextStepDto> getApplicationNextSteps(Long candidateId);
}

