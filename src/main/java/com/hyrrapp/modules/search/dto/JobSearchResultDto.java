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
    private String postedTime;
    private String logoText;
    private String companyClass;
    
    private Integer relevanceScore;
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

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobBadgeDto {
        private String type;
        private String text;
    }
}
