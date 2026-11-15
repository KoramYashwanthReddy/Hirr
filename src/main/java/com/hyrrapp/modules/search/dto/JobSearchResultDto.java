package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Clean, safe DTO representing a discovered job posting in search results.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchResultDto implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long companyId;
    private String title;
    private String subtitle;
    private String company;
    private String companyDomain;
    private String companyLogoUrl;
    private Boolean isCompanyVerified;
    private String employerVerificationStatus;
    private String companyProfileUrl;
    private String trustBadgeLabel;
    private String location;
    private Long locationId;
    private Long categoryId;
    private String categoryName;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String workplaceType;
    private String salary;
    private Integer salaryMin;
    private Integer salaryMax;
    private String description;
    
    @Builder.Default
    private List<String> responsibilities = new ArrayList<>();
    
    private String skills;
    
    @Builder.Default
    private List<String> skillsList = new ArrayList<>();
    
    private String currency;
    private String payPeriod;
    private String compensationType;
    private Boolean isSalaryNegotiable;
    private Boolean isSalaryDisclosed;
    private String requiredSkills;
    private String preferredSkills;
    private String requiredQualifications;
    private String preferredQualifications;
    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private String experienceRangeFormatted;
    private String educationRequirement;
    private String certificationsRequirement;
    private Boolean hasScreeningQuestions;

    private Integer applicantsCount;
    private Integer openingsCount;
    private Boolean requireResume;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiresAt;
    private String postedTime;
    private String freshnessLabel;
    private String freshnessCategory;
    private Boolean isClosingSoon;
    private String logoText;
    private String companyClass;
    
    private Integer relevanceScore;
    private Double matchScore;
    private Boolean isMatchScoreAvailable;
    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();
    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();
    private String matchSummaryExplanation;
    private Boolean isSaved;
    private Boolean isStarred;
    private Integer starCount;
    private Integer savedCount;
    private Boolean hasApplied;
    private Boolean easyApply;
    private Boolean earlyApplicant;
    private Boolean isFeatured;
    private String promotionTier;
    private LocalDateTime promotionExpiresAt;
    
    @Builder.Default
    private List<JobBadgeDto> badges = new ArrayList<>();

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

    // Module 23 — Candidate Job Matching API Integration & Match Score Standardization
    private com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto matchResult;

    // Module 37 — Recruiter Response Commitments & Pre-Application Responsiveness Signals
    private com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto responsivenessSignal;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobBadgeDto {
        private String type;
        private String text;
    }
}
