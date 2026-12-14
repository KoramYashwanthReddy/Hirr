package com.hyrrapp.jobs.dto;

import com.hyrrapp.jobs.model.JobPostingStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** Columns selected for job feeds; full description and forms stay on detail reads. */
public record JobPostingCardDto(
        Long id,
        Long companyId,
        String title,
        String location,
        String workplaceType,
        String employmentType,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        String currency,
        JobPostingStatus status,
        Integer applicationsCount,
        Integer viewsCount,
        Instant createdAt
) { }
