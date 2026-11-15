package com.hyrrapp.modules.jobs.workplace;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

/**
 * Service interface for resolving, formatting, and validating canonical workplace arrangements.
 */
public interface JobWorkplaceService {

    /**
     * Resolves the canonical JobWorkplaceArrangementDto from a job posting.
     */
    JobWorkplaceArrangementDto resolveWorkplaceArrangement(JobPosting job);

    /**
     * Validates employment type, work mode, and location requirements.
     *
     * @throws com.hyrrapp.common.exception.BadRequestException if validation fails
     */
    void validateWorkplaceArrangement(String employmentType, String workMode, String location);
}

