package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.recommendation.dto.DeterministicRelevanceScoreDto;

import java.util.List;

/**
 * Service contract for deterministic, transparent candidate-to-job relevance scoring (Module 31).
 * Completely non-AI: 100% reproducible, explainable, and bound to documented scoring policy rules.
 */
public interface DeterministicRelevanceScoringEngine {

    /**
     * Calculates the deterministic relevance score between explicit candidate and job parameters.
     */
    DeterministicRelevanceScoreDto calculateScore(
            List<String> candidateSkills,
            Double candidateExpYears,
            String candidateLocation,
            String candidateWorkMode,
            String candidateEmpType,
            List<String> requiredSkills,
            List<String> preferredSkills,
            Double minExpYears,
            String jobLocation,
            String jobWorkMode,
            String jobEmpType
    );

    /**
     * Calculates relevance score between an existing candidate and a job posting in the repository.
     */
    DeterministicRelevanceScoreDto evaluateCandidateForJob(Long candidateId, Long jobId);

    /**
     * Normalizes a skill string for case, punctuation, and whitespace insensitivity.
     */
    String normalizeSkill(String rawSkill);

    /**
     * Checks if two skills match directly or via the verified synonym dictionary.
     */
    boolean areSkillsEquivalent(String skillA, String skillB);
}

