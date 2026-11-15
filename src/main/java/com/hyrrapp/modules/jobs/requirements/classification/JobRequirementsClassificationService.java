package com.hyrrapp.modules.jobs.requirements.classification;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

public interface JobRequirementsClassificationService {

    /**
     * Resolves the complete requirement classification model for a given job posting.
     */
    JobRequirementsClassificationDto resolveClassification(JobPosting job);

    /**
     * Resolves the complete requirement classification model by job ID.
     */
    JobRequirementsClassificationDto getClassificationByJobId(Long jobId);

    /**
     * Validates and updates requirement classifications for an existing job posting.
     * Enforces ownership, uniqueness, and canonical skill integrity.
     */
    JobRequirementsClassificationDto updateClassification(UserPrincipal principal, Long jobId, UpdateRequirementClassificationRequest request);

    /**
     * Validates requirement classifications before persistence.
     */
    void validateClassification(UpdateRequirementClassificationRequest request);
}

