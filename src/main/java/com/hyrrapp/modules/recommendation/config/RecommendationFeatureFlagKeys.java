package com.hyrrapp.modules.recommendation.config;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Stable, uniquely identifiable feature flag keys for the HirrApp Recommendation Engine.
 * Integrates with the existing FeatureEvaluationEngine and CompanyOverrideService.
 */
public final class RecommendationFeatureFlagKeys {

    private RecommendationFeatureFlagKeys() {}

    /** Master switch for the recommendation engine */
    public static final String ENGINE_ENABLED = "recommendation.engine.enabled";

    /** Category-specific enablement flags */
    public static final String CATEGORY_JOBS_ENABLED = "recommendation.jobs.enabled";
    public static final String CATEGORY_SIMILAR_JOBS_ENABLED = "recommendation.similar_jobs.enabled";
    public static final String CATEGORY_COMPANIES_ENABLED = "recommendation.companies.enabled";
    public static final String CATEGORY_PEOPLE_ENABLED = "recommendation.people.enabled";
    public static final String CATEGORY_CANDIDATES_ENABLED = "recommendation.candidates.enabled";
    public static final String CATEGORY_SKILLS_ENABLED = "recommendation.skills.enabled";
    public static final String CATEGORY_CAREER_GROWTH_ENABLED = "recommendation.career_growth.enabled";
    public static final String CATEGORY_HIRING_ACTIONS_ENABLED = "recommendation.hiring_actions.enabled";
    public static final String CATEGORY_INTERVIEW_PREP_ENABLED = "recommendation.interview_prep.enabled";

    private static final Map<RecommendationCategory, String> CATEGORY_FLAG_MAP;

    static {
        Map<RecommendationCategory, String> map = new HashMap<>();
        map.put(RecommendationCategory.JOBS, CATEGORY_JOBS_ENABLED);
        map.put(RecommendationCategory.SIMILAR_JOBS, CATEGORY_SIMILAR_JOBS_ENABLED);
        map.put(RecommendationCategory.COMPANIES, CATEGORY_COMPANIES_ENABLED);
        map.put(RecommendationCategory.PEOPLE, CATEGORY_PEOPLE_ENABLED);
        map.put(RecommendationCategory.CANDIDATES, CATEGORY_CANDIDATES_ENABLED);
        map.put(RecommendationCategory.SKILLS, CATEGORY_SKILLS_ENABLED);
        map.put(RecommendationCategory.CAREER_GROWTH, CATEGORY_CAREER_GROWTH_ENABLED);
        map.put(RecommendationCategory.HIRING_ACTIONS, CATEGORY_HIRING_ACTIONS_ENABLED);
        map.put(RecommendationCategory.INTERVIEW_PREPARATION, CATEGORY_INTERVIEW_PREP_ENABLED);
        CATEGORY_FLAG_MAP = Collections.unmodifiableMap(map);
    }

    /**
     * Resolves the feature flag key for a given recommendation category.
     */
    public static String getFlagKeyForCategory(RecommendationCategory category) {
        if (category == null) return null;
        return CATEGORY_FLAG_MAP.get(category);
    }
}
