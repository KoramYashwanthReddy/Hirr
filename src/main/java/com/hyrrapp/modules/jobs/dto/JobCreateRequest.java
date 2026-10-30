package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;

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

    private Long userId;

    private String company;

    private String companyDomain;

    private LocalDateTime publishedAt;

    private LocalDateTime expiresAt;

    @NotBlank(message = "Job title is required")
    @Size(min = 2, max = 255, message = "Job title must be between 2 and 255 characters")
    private String title;

    @Size(max = 255, message = "Subtitle cannot exceed 255 characters")
    private String subtitle;

    @Size(max = 100, message = "Department cannot exceed 100 characters")
    private String department;

    private Long categoryId;

    @NotBlank(message = "Location is required")
    @Size(max = 255, message = "Location cannot exceed 255 characters")
    private String location;

    private Long locationId;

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

    private BigDecimal salaryMin;

    private BigDecimal salaryMax;

    private Boolean displaySalary;

    @Builder.Default
    private String payPeriod = "ANNUAL";

    @Builder.Default
    private String compensationType = "RANGE";

    @Builder.Default
    private Boolean isSalaryNegotiable = false;

    @Builder.Default
    private Boolean isSalaryDisclosed = true;

    @Size(max = 4000, message = "Job description cannot exceed 4000 characters")
    private String description;

    @Size(max = 3000, message = "Responsibilities cannot exceed 3000 characters")
    private String responsibilities;

    @Size(max = 1000, message = "Skills/Requirements cannot exceed 1000 characters")
    private String skills;

    @Size(max = 2000, message = "Required skills cannot exceed 2000 characters")
    private String requiredSkills;

    @Size(max = 2000, message = "Preferred skills cannot exceed 2000 characters")
    private String preferredSkills;

    @Size(max = 3000, message = "Required qualifications cannot exceed 3000 characters")
    private String requiredQualifications;

    @Size(max = 3000, message = "Preferred qualifications cannot exceed 3000 characters")
    private String preferredQualifications;

    private Integer minExperienceYears;

    private Integer maxExperienceYears;

    @Size(max = 150, message = "Education requirement cannot exceed 150 characters")
    private String educationRequirement;

    @Size(max = 500, message = "Certifications requirement cannot exceed 500 characters")
    private String certificationsRequirement;

    @Size(max = 2000, message = "Benefits description cannot exceed 2000 characters")
    private String benefits;

    private String customFields;

    private String requirements;

    private List<JobFormFieldDto> screeningQuestions;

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

    private Boolean hasScreeningQuestions;

    private Long assignedRecruiterId;

    private String assignedRecruiterName;

    private Long assignedHiringManagerId;

    private String assignedHiringManagerName;

    private String clientRequestId;
}
