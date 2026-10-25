package com.hyrrapp.jobs.dto;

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
public class UpdateJobRequest {

    @Size(max = 255, message = "Job title must not exceed 255 characters")
    private String title;

    private String description;
    private Long workspaceId;
    private String department;
    private String location;
    private String employmentType;
    private String workplaceType;
    private String experienceLevel;
    private BigDecimal minSalary;
    private BigDecimal maxSalary;
    private String currency;
    private String skillsRequired;

    private Long dynamicFormId;
    private Integer formVersion;
    private Instant applicationDeadline;

    /**
     * Client's expected version for optimistic locking verification.
     */
    private Long expectedVersion;
}
