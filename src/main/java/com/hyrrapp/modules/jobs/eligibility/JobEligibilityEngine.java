package com.hyrrapp.modules.jobs.eligibility;

import com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

/**
 * Authoritative Eligibility Engine for Module 16: Job Posting, Job Eligibility & Application Integration.
 * Evaluates canonical job lifecycle, publication windows, deadline boundaries, candidate account health,
 * duplicate submission constraints, and dynamic form requirements.
 */
public interface JobEligibilityEngine {

    /**
     * Evaluates whether a candidate is eligible to apply for a canonical job posting by ID and email.
     */
    ApplicationEligibilityResponse evaluateEligibility(Long jobId, String candidateEmail);

    /**
     * Evaluates whether an authenticated candidate user is eligible to apply for a canonical job posting.
     */
    ApplicationEligibilityResponse evaluateEligibility(Long jobId, User candidateUser);

    /**
     * Evaluates whether an authenticated candidate user is eligible to apply for a loaded JobPosting entity.
     */
    ApplicationEligibilityResponse evaluateEligibility(JobPosting job, User candidateUser);
}

