package com.hyrrapp.modules.recommendation.enums;

/**
 * Validated taxonomy of user activity, interaction, and recommendation exposure events.
 * Distinguishes between recommendation generation, API response, visible impressions,
 * user interactions, and downstream business conversions.
 */
public enum RecommendationActivityType {

    // 1. Recommendation Exposure Lifecycle
    RECOMMENDATION_GENERATED,
    RECOMMENDATION_RETURNED,
    RECOMMENDATION_IMPRESSION,

    // 2. Job Interactions
    JOB_RECOMMENDATION_CLICKED,
    JOB_VIEWED,
    JOB_SAVED,
    JOB_UNSAVED,
    JOB_APPLIED,
    JOB_DISMISSED,

    // 3. Company Interactions
    COMPANY_RECOMMENDATION_CLICKED,
    COMPANY_VIEWED,
    COMPANY_FOLLOWED,
    COMPANY_UNFOLLOWED,

    // 4. People & Peer Interactions
    PEOPLE_RECOMMENDATION_CLICKED,
    PROFILE_VIEWED,
    CONNECTION_REQUESTED,
    CONNECTION_ACCEPTED,

    // 5. Skill & Career Growth Interactions
    SKILL_RECOMMENDATION_CLICKED,
    CAREER_GROWTH_RECOMMENDATION_CLICKED,
    LEARNING_RESOURCE_OPENED,

    // 6. Generic & Explicit Feedback
    RECOMMENDATION_CLICKED,
    RECOMMENDATION_VIEWED,
    RECOMMENDATION_HELPFUL,
    RECOMMENDATION_NOT_HELPFUL,
    RECOMMENDATION_DISMISSED;

    @com.fasterxml.jackson.annotation.JsonCreator
    public static RecommendationActivityType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        if ("JOBS_RECOMMENDATION_CLICKED".equals(clean) || "SIMILAR_JOBS_RECOMMENDATION_CLICKED".equals(clean)) {
            return JOB_RECOMMENDATION_CLICKED;
        }
        if ("COMPANIES_RECOMMENDATION_CLICKED".equals(clean)) {
            return COMPANY_RECOMMENDATION_CLICKED;
        }
        if ("SKILLS_RECOMMENDATION_CLICKED".equals(clean)) {
            return SKILL_RECOMMENDATION_CLICKED;
        }
        if ("CANDIDATES_RECOMMENDATION_CLICKED".equals(clean)) {
            return PEOPLE_RECOMMENDATION_CLICKED;
        }
        for (RecommendationActivityType type : RecommendationActivityType.values()) {
            if (type.name().equalsIgnoreCase(clean)) {
                return type;
            }
        }
        if (clean.endsWith("_RECOMMENDATION_CLICKED")) {
            return RECOMMENDATION_CLICKED;
        }
        throw new IllegalArgumentException("Unknown recommendation activity type: " + value);
    }

    @com.fasterxml.jackson.annotation.JsonValue
    public String toValue() {
        return this.name();
    }

    /**
     * Determines if this activity represents an explicit or implicit positive affinity signal.
     */
    public boolean isPositiveSignal() {
        return switch (this) {
            case RECOMMENDATION_CLICKED,
                 JOB_RECOMMENDATION_CLICKED,
                 JOB_VIEWED,
                 JOB_SAVED,
                 JOB_APPLIED,
                 COMPANY_RECOMMENDATION_CLICKED,
                 COMPANY_VIEWED,
                 COMPANY_FOLLOWED,
                 PEOPLE_RECOMMENDATION_CLICKED,
                 PROFILE_VIEWED,
                 CONNECTION_REQUESTED,
                 CONNECTION_ACCEPTED,
                 SKILL_RECOMMENDATION_CLICKED,
                 CAREER_GROWTH_RECOMMENDATION_CLICKED,
                 LEARNING_RESOURCE_OPENED,
                 RECOMMENDATION_VIEWED,
                 RECOMMENDATION_HELPFUL -> true;
            default -> false;
        };
    }

    /**
     * Determines if this activity represents a negative suppression or dismissal signal.
     */
    public boolean isNegativeSignal() {
        return switch (this) {
            case JOB_DISMISSED,
                 JOB_UNSAVED,
                 COMPANY_UNFOLLOWED,
                 RECOMMENDATION_NOT_HELPFUL,
                 RECOMMENDATION_DISMISSED -> true;
            default -> false;
        };
    }

    /**
     * Determines if this activity represents a neutral exposure (impression) event.
     */
    public boolean isImpression() {
        return this == RECOMMENDATION_IMPRESSION;
    }
}
