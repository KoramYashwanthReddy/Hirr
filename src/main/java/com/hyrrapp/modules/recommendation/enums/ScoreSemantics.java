package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Explicit semantics describing the exact domain measurement of a recommendation score.
 * Enforces architectural boundary: different score types (compatibility, similarity, urgency, growth)
 * measure different phenomena and must NOT be blindly combined or compared without calibration.
 */
@Getter
public enum ScoreSemantics {

    JOB_RELEVANCE_SCORE(
            "Job Relevance",
            "Measures multi-factor alignment between candidate profile, verified skills, and job posting requirements [0–100].",
            0.0, 100.0, "%"
    ),
    JOB_SIMILARITY_SCORE(
            "Job Similarity",
            "Measures structural, tech-stack, and domain similarity between two job postings [0–100].",
            0.0, 100.0, "%"
    ),
    CANDIDATE_COMPATIBILITY_SCORE(
            "Candidate Compatibility",
            "Measures 7-dimension compatibility between candidate profile and job requisition [0–100].",
            0.0, 100.0, "%"
    ),
    CANDIDATE_SIMILARITY_SCORE(
            "Candidate Similarity",
            "Measures peer-to-peer talent similarity across skills, experience, and role seniority [0–100].",
            0.0, 100.0, "%"
    ),
    TALENT_POOL_RELEVANCE(
            "Talent Pool Relevance",
            "Measures candidate qualification match against an archetype talent pool criteria [0–100].",
            0.0, 100.0, "%"
    ),
    ACTION_PRIORITY(
            "Recruiter Action Priority",
            "Measures SLA-driven urgency, workflow blockers, and pipeline milestones [0–100].",
            0.0, 100.0, "pts"
    ),
    INTERVIEW_PREPARATION_PRIORITY(
            "Interview Preparation Priority",
            "Measures interview readiness countdown, feedback SLA escalation, and preparation completion [0–100].",
            0.0, 100.0, "pts"
    ),
    COMPANY_AFFINITY_SCORE(
            "Company Affinity",
            "Measures organizational culture, industry domain, and user following affinity [0–100].",
            0.0, 100.0, "%"
    ),
    CONNECTION_RELEVANCE_SCORE(
            "Connection Relevance",
            "Measures professional network value, shared competencies, and mutual graph affinity [0–100].",
            0.0, 100.0, "%"
    ),
    SKILL_GROWTH_SCORE(
            "Skill Growth Score",
            "Measures market demand, target requisition frequency, and career growth upside [0–100].",
            0.0, 100.0, "pts"
    );

    private final String displayName;
    private final String description;
    private final double minScore;
    private final double maxScore;
    private final String unit;

    ScoreSemantics(String displayName, String description, double minScore, double maxScore, String unit) {
        this.displayName = displayName;
        this.description = description;
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.unit = unit;
    }

    @JsonCreator
    public static ScoreSemantics fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (ScoreSemantics s : ScoreSemantics.values()) {
            if (s.name().equalsIgnoreCase(clean) || s.displayName.equalsIgnoreCase(value.trim())) {
                return s;
            }
        }
        throw new IllegalArgumentException("Unknown score semantics: " + value +
                ". Permitted: " + Arrays.toString(ScoreSemantics.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
