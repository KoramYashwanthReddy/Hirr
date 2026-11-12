package com.hyrrapp.modules.jobs.trust;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.time.Clock;

/**
 * Authoritative Service for validating trust signal consistency and provenance across HirrApp.
 */
public interface TrustConsistencyValidationService {

    /**
     * Evaluates trust signal consistency, provenance, and reconciliation for a job posting.
     */
    JobTrustAssessmentDto evaluateTrustConsistency(JobPosting job);

    /**
     * Overloaded method with explicit Clock for deterministic testing and replayability.
     */
    JobTrustAssessmentDto evaluateTrustConsistency(JobPosting job, Clock clock);
}

