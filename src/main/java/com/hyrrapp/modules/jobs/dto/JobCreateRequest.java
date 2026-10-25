package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standardized Canonical Request DTO for creating recruitment job postings.
 * Applicable across Company, Recruiter, and Super Admin workspaces.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobCreateRequest {

    private Long companyId;

    private String company;

    private String companyDomain;

    @NotBlank(message = "Job title is required")
    @Size(min = 2, max = 255, message = "Job title must be between 2 and 255 characters")
    private String title;

    @Size(max = 255, message = "Subtitle cannot exceed 255 characters")
    private String subtitle;

    @NotBlank(message = "Department is required")
    @Size(max = 100, message = "Department cannot exceed 100 characters")
    private String department;

    @NotBlank(message = "Location is required")
    @Size(max = 255, message = "Location cannot exceed 255 characters")
    private String location;

    @Builder.Default
    private String workMode = "On-site";

    @Builder.Default
    private String employmentType = "Full-time";

    @Builder.Default
    private String experienceLevel = "Mid-level";

    @Builder.Default
    @Min(value = 1, message = "Openings count must be at least 1")
    private Integer openingsCount = 1;

    private String salaryRange;

    @Builder.Default
    private String currency = "INR";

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

    private String postedBy;

    private String contactEmail;

    private String notificationEmail;

    private String applicationDeadline;

    @Builder.Default
    private String status = "ACTIVE";

    @Builder.Default
    private Boolean requireResume = true;

    @Builder.Default
    private Boolean autoReply = true;

    private Long dynamicFormId;

    private Integer formVersion;
}
