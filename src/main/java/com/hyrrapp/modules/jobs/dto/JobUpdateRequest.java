package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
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

    private Long categoryId;

    @Size(max = 255, message = "Location cannot exceed 255 characters")
    private String location;

    private Long locationId;

    private String workMode;

    private String employmentType;

    private String experienceLevel;

    @Min(value = 1, message = "Openings count must be at least 1")
    private Integer openingsCount;

    private String salaryRange;

    private String currency;

    private BigDecimal salaryMin;

    private BigDecimal salaryMax;

    private Boolean displaySalary;

    private String payPeriod;

    private String compensationType;

    private Boolean isSalaryNegotiable;

    private Boolean isSalaryDisclosed;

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

    private String contactEmail;

    private String notificationEmail;

    private String applicationDeadline;

    private String status;

    private Boolean requireResume;

    private Boolean autoReply;

    private Long dynamicFormId;

    private Integer formVersion;

    private Boolean hasScreeningQuestions;

    private Long userId;

    private LocalDateTime publishedAt;

    private LocalDateTime expiresAt;

    private Long version;

    private Long assignedRecruiterId;

    private String assignedRecruiterName;

    private Long assignedHiringManagerId;

    private String assignedHiringManagerName;
}
