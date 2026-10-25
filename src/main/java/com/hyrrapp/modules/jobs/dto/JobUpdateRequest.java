package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standardized Canonical Request DTO for updating existing job postings.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobUpdateRequest {

    @Size(min = 2, max = 255, message = "Job title must be between 2 and 255 characters")
    private String title;

    @Size(max = 255, message = "Subtitle cannot exceed 255 characters")
    private String subtitle;

    @Size(max = 100, message = "Department cannot exceed 100 characters")
    private String department;

    @Size(max = 255, message = "Location cannot exceed 255 characters")
    private String location;

    private String workMode;

    private String employmentType;

    private String experienceLevel;

    @Min(value = 1, message = "Openings count must be at least 1")
    private Integer openingsCount;

    private String salaryRange;

    private String currency;

    private Double salaryMin;

    private Double salaryMax;

    private Boolean displaySalary;

    @Size(max = 2000, message = "Job description cannot exceed 2000 characters")
    private String description;

    @Size(max = 2000, message = "Responsibilities cannot exceed 2000 characters")
    private String responsibilities;

    @Size(max = 1000, message = "Skills/Requirements cannot exceed 1000 characters")
    private String skills;

    private String requirements;

    private String contactEmail;

    private String notificationEmail;

    private String applicationDeadline;

    private String status;

    private Boolean requireResume;

    private Boolean autoReply;

    private Long dynamicFormId;

    private Integer formVersion;

    private Long version;
}
