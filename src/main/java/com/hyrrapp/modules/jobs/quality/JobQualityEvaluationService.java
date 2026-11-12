package com.hyrrapp.modules.jobs.quality;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.time.Clock;

/**
 * Single Authoritative Evaluation Service for Job Freshness, Data Completeness,
 * and Stale Information Detection (Module 14).
 */
public interface JobQualityEvaluationService {

    /**
     * Evaluates information quality (freshness and completeness) for a given JobPosting entity.
     *
     * @param job the job entity to evaluate
     * @return standardized JobInformationQualityDto
     */
    JobInformationQualityDto evaluateQuality(JobPosting job);

    /**
     * Evaluates information quality using a specific evaluation Clock for deterministic testing.
     *
     * @param job the job entity to evaluate
     * @param clock custom clock instance
     * @return standardized JobInformationQualityDto
     */
    JobInformationQualityDto evaluateQuality(JobPosting job, Clock clock);

    /**
     * Returns the active freshness policy threshold in days.
     */
    int getFreshnessThresholdDays();

    /**
     * Sets a custom system clock for deterministic unit and integration testing.
     */
    void setClock(Clock clock);
}

