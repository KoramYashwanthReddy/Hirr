package com.hyrrapp.modules.recommendation.explainability.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;

/**
 * Service contract for Module 18: Existing Job Matching Engine Integration & Explainable Match Scoring.
 * Produces deterministic, explainable match evaluations where every score is traceable to explicit job requirements,
 * supported candidate evidence, data provenance, and documented scoring rules.
 */
public interface ExplainableMatchScoringService {

    /**
     * Calculates or retrieves a deterministic, explainable match evaluation for a candidate against a job.
     *
     * @param principal authenticated user (candidate self-evaluating or authorized recruiter)
     * @param jobId target job posting ID
     * @param candidateId candidate user ID (null for self-evaluation)
     * @param forceRecompute whether to bypass cache and recompute from latest source data
     * @return structured explainable match result
     */
    ExplainableMatchResultDto evaluateExplainableMatch(UserPrincipal principal, Long jobId, Long candidateId, boolean forceRecompute);

    /**
     * Invalidates any cached or persisted match evaluation when underlying candidate or job data changes.
     *
     * @param candidateId candidate user ID
     * @param jobId target job ID (optional; if null, invalidates all matches for candidate)
     */
    void invalidateMatch(Long candidateId, Long jobId);
}

