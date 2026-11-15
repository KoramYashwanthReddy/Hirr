package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Enriched job recommendation response DTO for candidate feeds.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobRecommendationDto extends BaseRecommendationDto {

    private Long jobId;
    private String title;
    private Long companyId;
    private String companyName;
    private String companyLogoUrl;
    private String location;
    private String workMode;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String salaryRange;

    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> reasonCodes = new ArrayList<>();

    @Builder.Default
    private List<String> reasonDescriptions = new ArrayList<>();

    private String scoreInterpretation;
    private Boolean isSaved;
    private Boolean isStarred;
    private Boolean hasApplied;
    private Integer openingsCount;
    private String applicationDeadline;

    // Module 20 — Consolidated Transparency across Recommendation Feeds & Search
    private com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensation;
    private com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceArrangement;
    private com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsSummary;
    private com.hyrrapp.modules.jobs.information.JobInformationHandlingDto informationHandling;

    // Module 23 — Candidate Job Matching API Integration & Match Score Standardization
    private com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto canonicalMatchResult;
}
