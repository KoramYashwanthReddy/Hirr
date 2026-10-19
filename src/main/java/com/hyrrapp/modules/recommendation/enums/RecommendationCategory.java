package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Categorical taxonomy for all HirrApp Recommendation Engine workstreams.
 * Provides stable JSON serialization and case-insensitive resolution.
 */
@Getter
public enum RecommendationCategory {

    JOBS(
            "Jobs",
            "Personalized job postings matching candidate skills, location, and career preferences.",
            "Phase 2: Job Matching & Discovery",
            true, false, false
    ),
    SIMILAR_JOBS(
            "Similar Jobs",
            "Jobs similar in role, tech stack, and scope to a currently viewed posting.",
            "Phase 2: Job Matching & Discovery",
            true, false, false
    ),
    COMPANIES(
            "Companies",
            "Recommended hiring companies and prospective employers to follow.",
            "Phase 3: Social & Talent Discovery",
            true, false, false
    ),
    PEOPLE(
            "People & Connections",
            "Professional peers, mentors, and recruiters in relevant industries.",
            "Phase 3: Social & Talent Discovery",
            true, true, false
    ),
    CANDIDATES(
            "Candidates",
            "Curated candidate discovery for authorized recruiters and hiring managers.",
            "Phase 4: Recruiter Talent Discovery",
            false, true, true
    ),
    SKILLS(
            "Skills & Learning",
            "High-demand skill gap recommendations for career trajectory enhancement.",
            "Phase 3: Social & Talent Discovery",
            true, false, false
    ),
    CAREER_GROWTH(
            "Career Growth",
            "Milestone actions and track progression suggestions.",
            "Phase 3: Social & Talent Discovery",
            true, false, false
    ),
    HIRING_ACTIONS(
            "Hiring Actions",
            "Urgent requisition actions, pipeline alerts, and pending reviews.",
            "Phase 4: Recruiter Talent Discovery",
            false, true, true
    ),
    INTERVIEW_PREPARATION(
            "Interview Preparation",
            "Evaluation rubrics, question prompts, and candidate briefing recommendations.",
            "Phase 5: Advanced Ranking & Explanations",
            false, false, true
    );

    private final String displayName;
    private final String description;
    private final String owningPhase;
    private final boolean jobSeekerAccessible;
    private final boolean recruiterAccessible;
    private final boolean companyTenantRestricted;

    RecommendationCategory(String displayName,
                           String description,
                           String owningPhase,
                           boolean jobSeekerAccessible,
                           boolean recruiterAccessible,
                           boolean companyTenantRestricted) {
        this.displayName = displayName;
        this.description = description;
        this.owningPhase = owningPhase;
        this.jobSeekerAccessible = jobSeekerAccessible;
        this.recruiterAccessible = recruiterAccessible;
        this.companyTenantRestricted = companyTenantRestricted;
    }

    @JsonCreator
    public static RecommendationCategory fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (RecommendationCategory cat : RecommendationCategory.values()) {
            if (cat.name().equalsIgnoreCase(clean) || cat.displayName.equalsIgnoreCase(value.trim())) {
                return cat;
            }
        }
        throw new IllegalArgumentException("Unknown recommendation category: " + value + 
                ". Permitted values: " + Arrays.toString(RecommendationCategory.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
