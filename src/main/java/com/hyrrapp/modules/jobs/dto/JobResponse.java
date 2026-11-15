package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;

/**
 * Standardized Canonical Response DTO for recruitment job postings across all workspaces.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobResponse {

    private Long id;

    private String reqCode;

    private Long companyId;

    private Long userId;

    private String company;

    private String companyDomain;

    private String title;

    private String subtitle;

    private String department;

    private Long categoryId;

    private String categoryName;

    private String location;

    private Long locationId;

    private String workMode;

    private String employmentType;

    private String experienceLevel;

    private String salaryRange;

    private String currency;

    private BigDecimal salaryMin;

    private BigDecimal salaryMax;

    private String payPeriod;

    private String compensationType;

    private Boolean isSalaryNegotiable;

    private Boolean isSalaryDisclosed;

    private String status;

    private Integer openingsCount;

    private Integer applicationsCount;

    private Integer viewsCount;

    private Integer savedCount;

    private Long assignedRecruiterId;

    private String assignedRecruiterName;

    private Long assignedHiringManagerId;

    private String assignedHiringManagerName;

    private String description;

    private String responsibilities;

    private String skills;

    private String requiredSkills;

    private String preferredSkills;

    private String requiredQualifications;

    private String preferredQualifications;

    private Integer minExperienceYears;

    private Integer maxExperienceYears;

    private String experienceRangeFormatted;

    private String educationRequirement;

    private String certificationsRequirement;

    private String benefits;

    private String customFields;

    private Boolean hasScreeningQuestions;

    private List<JobFormFieldDto> screeningQuestions;

    private String requirements;

    private String postedBy;

    private String contactEmail;

    private String notificationEmail;

    private String applicationDeadline;

    private Boolean requireResume;

    private Boolean autoReply;

    private Long dynamicFormId;

    private Integer formVersion;

    private Long version;

    private LocalDateTime publishedAt;

    private LocalDateTime expiresAt;

    private LocalDateTime scheduledPublishAt;

    private LocalDateTime closedAt;

    private String closeReason;

    private LocalDateTime pausedAt;

    private String approvalStatus;

    private String approvalNotes;

    private String approvedBy;

    private LocalDateTime approvedAt;

    private Boolean isFeatured;

    private String promotionTier;

    private LocalDateTime promotionExpiresAt;

    private Boolean hasActivePromotion;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private String createdOnFormatted;

    // Module 46 — Verified Employer & Job Authenticity Trust Network
    private Boolean employerVerified;

    private String employerVerificationStatus;

    private String jobAuthenticityStatus;

    private String trustBadgeLabel;

    // Module 14 — Job Freshness, Data Completeness & Stale Information Detection
    private com.hyrrapp.modules.jobs.quality.JobInformationQualityDto informationQuality;

    // Module 15 — Trust Signal Consistency, Provenance & End-to-End Verification
    private com.hyrrapp.modules.jobs.trust.JobTrustAssessmentDto trustAssessment;

    // Module 16 — Salary Disclosure, Compensation Range, Currency & Negotiability Standardization
    private com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensation;

    // Module 17 — Employment Type, Work Mode, Workplace Location & Working Conditions Integration
    private com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceArrangement;

    // Module 18 — Benefits, Experience Requirements, Qualifications & Job Requirement Completeness
    private com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsSummary;

    // Module 19 — Missing, Unavailable, Unverified & Conflicting Job Information Handling
    private com.hyrrapp.modules.jobs.information.JobInformationHandlingDto informationHandling;
}
