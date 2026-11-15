package com.hyrrapp.modules.jobs.trust;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

/**
 * Service for evaluating and assembling candidate-safe verification evidence across
 * employer identity, recruiter authorization, and job authenticity.
 */
public interface JobVerificationEvidenceService {

    /**
     * Resolves complete verification evidence for a loaded job posting entity.
     */
    JobVerificationEvidenceDto resolveVerificationEvidence(JobPosting job);

    /**
     * Resolves complete verification evidence by job identifier.
     */
    JobVerificationEvidenceDto resolveVerificationEvidence(Long jobId);
}

