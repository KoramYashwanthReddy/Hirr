package com.hyrrapp.modules.jobs.requirements;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

public interface JobRequirementsService {

    /**
     * Resolves the canonical structured job requirements, parsed benefits, experience specs,
     * fresher eligibility, qualifications, skills, and overall completeness evaluation.
     */
    JobRequirementsDto resolveRequirements(JobPosting job);

    /**
     * Validates requirement boundaries for job creation and update operations.
     */
    void validateRequirements(Integer minExperience, Integer maxExperience, Boolean fresherEligible, String education, String skills);
}

