package com.hyrrapp.modules.jobs.information;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.util.List;

public interface JobInformationHandlingService {

    /**
     * Evaluates explicit information states across all key job fields,
     * detecting missing, undisclosed, unverified, and conflicting data.
     */
    JobInformationHandlingDto evaluateInformationHandling(JobPosting job, boolean isRecruiterOrAdmin);

    /**
     * Detects deterministic structured conflicts across job attributes.
     */
    List<JobInformationConflictDto> detectConflicts(JobPosting job);

    /**
     * Handles verification invalidation when verified job attributes change.
     */
    void handleFieldChanges(JobPosting existingJob, JobPosting incomingChanges);
}

