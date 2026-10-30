package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standardized Request DTO for saving and updating recruitment job drafts.
 * Supports partial/incomplete fields for iterative form completion.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobDraftRequest {

    private Long companyId;

    private Long userId;

    private String company;

    private String companyDomain;

    @Size(max = 255, message = "Job title cannot exceed 255 characters")
    private String title;

    @Size(max = 255, message = "Subtitle cannot exceed 255 characters")
    private String subtitle;

    @Size(max = 100, message = "Department cannot exceed 100 characters")
    private String department;

    @Size(max = 255, message = "Location cannot exceed 255 characters")
    private String location;

    private Long categoryId;

    private Long locationId;

    @Builder.Default
    private String workMode = "On-site";

    @Builder.Default
    private String employmentType = "Full-time";

    @Builder.Default
    private String experienceLevel = "Mid-level";

    @Builder.Default
    private Integer openingsCount = 1;

    private String salaryRange;

    @Builder.Default
    private String currency = "INR";

    private java.math.BigDecimal salaryMin;

    private java.math.BigDecimal salaryMax;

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

    @Size(max = 1000, message = "Skills cannot exceed 1000 characters")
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

    private java.util.List<com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto> screeningQuestions;

    private String requirements;

    private String postedBy;

    private String contactEmail;

    private String notificationEmail;

    private String applicationDeadline;

    @Builder.Default
    private Boolean requireResume = true;

    @Builder.Default
    private Boolean autoReply = true;

    private Long dynamicFormId;

    private Integer formVersion;

    private Long version;

    public void setSalaryMin(Double val) {
        this.salaryMin = val != null ? java.math.BigDecimal.valueOf(val) : null;
    }

    public void setSalaryMax(Double val) {
        this.salaryMax = val != null ? java.math.BigDecimal.valueOf(val) : null;
    }

    public static class JobDraftRequestBuilder {
        public JobDraftRequestBuilder salaryMin(Double val) {
            this.salaryMin = val != null ? java.math.BigDecimal.valueOf(val) : null;
            return this;
        }

        public JobDraftRequestBuilder salaryMax(Double val) {
            this.salaryMax = val != null ? java.math.BigDecimal.valueOf(val) : null;
            return this;
        }
    }
}
