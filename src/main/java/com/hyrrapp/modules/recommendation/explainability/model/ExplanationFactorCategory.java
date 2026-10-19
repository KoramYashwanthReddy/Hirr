package com.hyrrapp.modules.recommendation.explainability.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Categorical taxonomy of evidence-based factors that explain why a recommendation was generated and ranked.
 */
@Getter
public enum ExplanationFactorCategory {

    SKILL_ALIGNMENT(
            "Skill Alignment",
            "Demonstrated overlap between required/preferred competencies and recorded user or candidate skills."
    ),
    LOCATION_PREFERENCE(
            "Location Preference",
            "Geographic and work-arrangement compatibility (remote, hybrid, on-site, target metropolitan areas)."
    ),
    EXPERIENCE_ALIGNMENT(
            "Experience Alignment",
            "Years of professional experience, seniority tenure, and career stage fit."
    ),
    ROLE_AND_DOMAIN(
            "Role & Domain",
            "Functional specialization, department, industry domain, and target title alignment."
    ),
    EMPLOYMENT_TYPE(
            "Employment Type",
            "Full-time, contract, internship, or part-time structural alignment."
    ),
    COMPANY_AFFINITY(
            "Company Affinity",
            "Direct interest, company size, culture, hiring velocity, or organizational alignment."
    ),
    SOCIAL_GRAPH(
            "Social Graph",
            "Mutual connections, recruiter relationships, alumni networks, or follow connections."
    ),
    CAREER_TRAJECTORY(
            "Career Trajectory",
            "Target learning tracks, high-demand skill gaps, and professional progression readiness."
    ),
    WORKFLOW_URGENCY(
            "Workflow Urgency",
            "SLA deadlines, overdue interview feedback, unreviewed candidates, or operational blockers."
    ),
    TEMPORAL_FRESHNESS(
            "Temporal Freshness",
            "Recency of publication, recently updated requisition attributes, or active hiring windows."
    );

    private final String displayName;
    private final String description;

    ExplanationFactorCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static ExplanationFactorCategory fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (ExplanationFactorCategory c : ExplanationFactorCategory.values()) {
            if (c.name().equalsIgnoreCase(clean) || c.displayName.equalsIgnoreCase(value.trim())) {
                return c;
            }
        }
        throw new IllegalArgumentException("Unknown explanation factor category: " + value +
                ". Permitted: " + Arrays.toString(ExplanationFactorCategory.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
