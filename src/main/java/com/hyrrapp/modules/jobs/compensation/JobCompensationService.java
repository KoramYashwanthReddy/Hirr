package com.hyrrapp.modules.jobs.compensation;

import com.hyrrapp.modules.superadmin.entity.JobPosting;

import java.math.BigDecimal;

/**
 * Service interface for standardized compensation formatting, validation, and projection.
 */
public interface JobCompensationService {

    /**
     * Resolves the canonical compensation DTO from a job posting, taking viewer authorization into account.
     *
     * @param job                       The job posting entity
     * @param canSeePrivateCompensation Whether the viewer is authorized to see confidential salary bounds
     * @return Canonical JobCompensationDto
     */
    JobCompensationDto resolveCompensation(JobPosting job, boolean canSeePrivateCompensation);

    /**
     * Validates compensation bounds before creation or update.
     *
     * @throws com.hyrrapp.common.exception.BadRequestException if validation fails
     */
    void validateCompensation(BigDecimal min, BigDecimal max, String currency, String period, Boolean isDisclosed);
}

