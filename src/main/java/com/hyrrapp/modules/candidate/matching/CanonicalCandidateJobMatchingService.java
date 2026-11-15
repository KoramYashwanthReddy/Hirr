package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.util.List;
import java.util.Map;

/**
 * Standardized Canonical Candidate-to-Job Matching Service for Module 23.
 *
 * Integrates candidate data and job requirements into an authoritative, standardized
 * compatibility evaluation without arbitrary weights or fabricated results.
 */
public interface CanonicalCandidateJobMatchingService {

    /**
     * Evaluates canonical compatibility for an authenticated candidate against a job posting.
     * Enforces candidate privacy and returns structured unavailable states when profile is incomplete.
     *
     * @param principal authenticated candidate
     * @param jobId     target job ID
     * @return canonical match result
     */
    CanonicalMatchResultDto evaluateJobMatch(UserPrincipal principal, Long jobId);

    /**
     * Evaluates canonical compatibility for a given candidate ID and job ID (Authorized recruiter or internal pipeline).
     *
     * @param candidateId candidate user ID
     * @param jobId       target job ID
     * @return canonical match result
     */
    CanonicalMatchResultDto evaluateJobMatch(Long candidateId, Long jobId);

    /**
     * Batch evaluates canonical compatibility for a candidate against a list of job postings
     * with ZERO N+1 database queries.
     *
     * @param candidateId candidate user ID
     * @param jobs        list of job postings
     * @return Map of Job ID to CanonicalMatchResultDto
     */
    Map<Long, CanonicalMatchResultDto> batchEvaluateJobMatches(Long candidateId, List<JobPosting> jobs);
}

