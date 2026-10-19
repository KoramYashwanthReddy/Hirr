package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;
import java.util.Set;

/**
 * High-level grouping of recommendation categories sharing common ranking dynamics,
 * score scales, and candidate evaluation semantics.
 */
@Getter
public enum RankingFamily {

    OPPORTUNITY_MATCHING(
            "Opportunity Matching",
            "Job postings and career opportunities evaluated for job seekers.",
            Set.of(RecommendationCategory.JOBS, RecommendationCategory.SIMILAR_JOBS),
            Set.of(ScoreSemantics.JOB_RELEVANCE_SCORE, ScoreSemantics.JOB_SIMILARITY_SCORE)
    ),
    TALENT_ACQUISITION(
            "Talent Acquisition",
            "Candidate discovery, similarity modeling, and talent pool curation for recruiters.",
            Set.of(RecommendationCategory.CANDIDATES),
            Set.of(ScoreSemantics.CANDIDATE_COMPATIBILITY_SCORE, ScoreSemantics.CANDIDATE_SIMILARITY_SCORE, ScoreSemantics.TALENT_POOL_RELEVANCE)
    ),
    WORKFLOW_PRODUCTIVITY(
            "Workflow Productivity",
            "SLA-driven task prioritization, pipeline blockers, and interview readiness.",
            Set.of(RecommendationCategory.HIRING_ACTIONS, RecommendationCategory.INTERVIEW_PREPARATION),
            Set.of(ScoreSemantics.ACTION_PRIORITY, ScoreSemantics.INTERVIEW_PREPARATION_PRIORITY)
    ),
    PROFESSIONAL_GRAPH(
            "Professional Graph",
            "Companies, peers, and professional network connections.",
            Set.of(RecommendationCategory.COMPANIES, RecommendationCategory.PEOPLE),
            Set.of(ScoreSemantics.COMPANY_AFFINITY_SCORE, ScoreSemantics.CONNECTION_RELEVANCE_SCORE)
    ),
    CAREER_DEVELOPMENT(
            "Career Development",
            "Skill gap remediation and milestone career growth actions.",
            Set.of(RecommendationCategory.SKILLS, RecommendationCategory.CAREER_GROWTH),
            Set.of(ScoreSemantics.SKILL_GROWTH_SCORE)
    );

    private final String displayName;
    private final String description;
    private final Set<RecommendationCategory> supportedCategories;
    private final Set<ScoreSemantics> supportedSemantics;

    RankingFamily(String displayName,
                  String description,
                  Set<RecommendationCategory> supportedCategories,
                  Set<ScoreSemantics> supportedSemantics) {
        this.displayName = displayName;
        this.description = description;
        this.supportedCategories = supportedCategories;
        this.supportedSemantics = supportedSemantics;
    }

    public static RankingFamily fromCategory(RecommendationCategory category) {
        if (category == null) {
            return OPPORTUNITY_MATCHING;
        }
        for (RankingFamily family : RankingFamily.values()) {
            if (family.supportedCategories.contains(category)) {
                return family;
            }
        }
        return OPPORTUNITY_MATCHING;
    }

    @JsonCreator
    public static RankingFamily fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (RankingFamily f : RankingFamily.values()) {
            if (f.name().equalsIgnoreCase(clean) || f.displayName.equalsIgnoreCase(value.trim())) {
                return f;
            }
        }
        throw new IllegalArgumentException("Unknown ranking family: " + value +
                ". Permitted: " + Arrays.toString(RankingFamily.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
