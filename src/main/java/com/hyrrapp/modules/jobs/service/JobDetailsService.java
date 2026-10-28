package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

/**
 * Service contract for Module 22: Job Details, Employer Information & Job Transparency.
 * Authoritative provider for job availability, verified employer metadata, compensation disclosure,
 * application lifecycle validation, and user interaction continuity.
 */
public interface JobDetailsService {

    /**
     * Retrieves full, authoritative job details with verified employer transparency
     * and user-specific application/starred state.
     */
    JobDetailDto getJobDetails(Long jobId, UserPrincipal principal);

    /**
     * Overload for ID-based current user resolution.
     */
    JobDetailDto getJobDetails(Long jobId, Long userId);

    /**
     * Enriches a canonical JobPosting entity with transient employer transparency and application state.
     */
    JobPosting enrichJobPosting(JobPosting job, UserPrincipal principal);
}
