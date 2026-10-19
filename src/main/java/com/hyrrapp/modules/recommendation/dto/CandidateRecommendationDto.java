package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Privacy-governed candidate recommendation DTO for authorized recruiter and hiring manager funnels.
 * Contains strictly sanitized professional summaries without sensitive security or private contact data.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateRecommendationDto extends BaseRecommendationDto {

    private Long candidateId;
    private String fullName;
    private String headline;
    private String location;
    private String avatarUrl;
    private Double yearsOfExperience;
    private String experienceSummary;

    @Builder.Default
    private List<String> verifiedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();

    private Integer skillMatchScore;
    private Double compatibilityScore;
    private String compatibilityLevel;
    private Integer matchedSkillsCount;
    private Integer missingSkillsCount;

    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();

    private String experienceAlignment;
    private String qualificationSummary;
    private String preferenceFit;
    private Boolean hasApplied;
    private Boolean isSaved;
    private String matchExplanation;
    private String availabilityStatus;

    @Builder.Default
    private List<String> preferredWorkModes = new ArrayList<>();

    private Long targetRequisitionId;
    private String targetRequisitionTitle;
}
