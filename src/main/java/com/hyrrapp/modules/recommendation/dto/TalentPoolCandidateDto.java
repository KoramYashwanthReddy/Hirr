package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Candidate representation surfaced within an authorized talent pool (Module 18).
 * Note: Relevance score represents alignment with the talent pool criteria.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TalentPoolCandidateDto extends BaseRecommendationDto {

    private Long candidateId;
    private String fullName;
    private String headline;
    private String location;
    private String avatarUrl;
    private Double yearsOfExperience;
    private String experienceSummary;

    /**
     * Relevance score for this candidate within the talent pool (0.0 to 100.0%).
     */
    private Double relevanceScore;

    /**
     * Tier: HIGH_RELEVANCE, MODERATE_RELEVANCE, EMERGING_FIT.
     */
    private String relevanceLevel;

    /**
     * Explicit indicator: always "TALENT_POOL_RELEVANCE" to distinguish from job compatibility and candidate similarity.
     */
    @Builder.Default
    private String scoreType = "TALENT_POOL_RELEVANCE";

    private String poolId;
    private String poolName;
    private String poolType;

    @Builder.Default
    private List<String> matchedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> verifiedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingSkills = new ArrayList<>();

    private String relevanceExplanation;
    private Boolean hasApplied;
    private Long targetJobId;
    private String targetJobTitle;
    private String currentStage;
}
