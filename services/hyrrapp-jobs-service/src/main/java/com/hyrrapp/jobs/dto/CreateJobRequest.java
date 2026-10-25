package com.hyrrapp.jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateJobRequest {

    @NotBlank(message = "Job title is required")
    @Size(max = 255, message = "Job title must not exceed 255 characters")
    private String title;

    @NotBlank(message = "Job description is required")
    private String description;

    private Long workspaceId;
    private String department;
    private String location;
    private String employmentType; // FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP, REMOTE
    private String workplaceType;  // ON_SITE, HYBRID, REMOTE
    private String experienceLevel;
    private BigDecimal minSalary;
    private BigDecimal maxSalary;
    private String currency;
    private String skillsRequired;

    private Long dynamicFormId;
    private Integer formVersion;
    private Instant applicationDeadline;

    /**
     * Optional initial publish flag. If true, job will transition to PUBLISHED directly if validations pass.
     */
    private Boolean publishImmediately;
}
