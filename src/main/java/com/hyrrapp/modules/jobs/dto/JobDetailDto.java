package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Canonical Job Details & Transparency DTO for HirrApp Candidate & Recruitment Experience.
 * Provides transparent job requirements, employer credentials, compensation ranges,
 * application lifecycle, and user-specific interaction states.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobDetailDto implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long companyId;
    private Long userId;
    private String title;
    private String subtitle;
    private String company;
    private String companyName;
    private String companyDomain;
    private String companyLogoUrl;
    private String logoText;
    private String companyClass;
    private String companyIndustry;
    private String companySize;
    private String companyWebsite;
    private String companyDescription;
    private String companyLocation;
    private Boolean isCompanyVerified;
    private String companyProfileUrl;

    private EmployerTransparencyDto employer;

    private String location;
    private Long locationId;
    private String workMode;
    private String workplaceType;
    private String employmentType;
    private String department;
    private Long categoryId;
    private String categoryName;
    private String experienceLevel;
    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private String experienceRangeFormatted;
    private String educationRequirement;
    private String certificationsRequirement;

    private String salary;
    private String salaryRange;
    private String salaryDisplay;
    private BigDecimal salaryMin;
    private BigDecimal salaryMax;
    private String currency;
    private String payPeriod;
    private String compensationType;
    private Boolean isSalaryNegotiable;
    private Boolean isSalaryDisclosed;

    public String getSalaryCurrency() {
        return currency;
    }

    public String getSalaryDisplay() {
        if (salaryDisplay != null) {
            return salaryDisplay;
        }
        return salary != null ? salary : salaryRange;
    }

    private String description;
    @Builder.Default
    private List<String> responsibilities = new ArrayList<>();
    private String skills;
    @Builder.Default
    private List<String> skillsList = new ArrayList<>();
    private String requiredSkills;
    @Builder.Default
    private List<String> requiredSkillsList = new ArrayList<>();
    private String preferredSkills;
    @Builder.Default
    private List<String> preferredSkillsList = new ArrayList<>();
    private String requiredQualifications;
    @Builder.Default
    private List<String> requiredQualificationsList = new ArrayList<>();
    private String preferredQualifications;
    @Builder.Default
    private List<String> preferredQualificationsList = new ArrayList<>();

    private Integer openingsCount;
    private String benefits;
    private String customFields;
    private Integer applicationsCount;
    private Integer viewsCount;
    private Integer savedCount;
    private Integer starCount;
    private Long totalStars;

    public Integer getStarCount() {
        return starCount != null ? starCount : (savedCount != null ? savedCount : 0);
    }

    public Long getTotalStars() {
        return totalStars != null ? totalStars : (savedCount != null ? savedCount.longValue() : 0L);
    }
    private Boolean requireResume;
    private Boolean autoReply;

    private String status;
    private String approvalStatus;
    private Boolean isOpen;
    private Boolean isExpired;
    private Boolean isClosed;
    private Boolean isPaused;

    private Boolean hasApplied;
    private String applicationStatus;
    private Long applicationId;
    private LocalDateTime appliedAt;
    private Boolean canApply;

    private Boolean isStarred;
    private Boolean isSaved;
    private Boolean easyApply;
    private String externalApplyUrl;

    private Boolean hasScreeningQuestions;
    private List<JobFormFieldDto> screeningQuestions;

    private Boolean isFeatured;
    private String promotionTier;
    private LocalDateTime promotionExpiresAt;

    private LocalDateTime publishedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String postedTime;

    @Builder.Default
    private List<JobSearchResultDto.JobBadgeDto> badges = new ArrayList<>();

    @Builder.Default
    private List<JobSearchResultDto> relatedJobs = new ArrayList<>();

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

    // Module 22 — Job Requirements Classification & Required-versus-Preferred Skills Mapping
    private com.hyrrapp.modules.jobs.requirements.classification.JobRequirementsClassificationDto requirementsClassification;

    // Module 23 — Candidate Job Matching API Integration & Match Score Standardization
    private com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto matchResult;

    // Module 32 — Employer, Recruiter, Job Authenticity & Verification Evidence Presentation
    private com.hyrrapp.modules.jobs.dto.JobRecruiterDto recruiter;
    private com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto verificationEvidence;

    // Module 37 — Recruiter Response Commitments & Pre-Application Responsiveness Signals
    private com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto responsivenessSignal;
}
