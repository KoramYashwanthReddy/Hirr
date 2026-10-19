package com.hyrrapp.modules.recommendation.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/**
 * Enumeration of available ranking strategy engines in HirrApp.
 */
@Getter
public enum RankingStrategyType {

    OPPORTUNITY_MATCHING_STRATEGY(
            "Opportunity Matching Strategy",
            "Ranks jobs using skill alignment, preference boost, and temporal freshness decay."
    ),
    TALENT_ACQUISITION_STRATEGY(
            "Talent Acquisition Strategy",
            "Ranks candidates using 7-dimension compatibility, seniority fit, and application state."
    ),
    WORKFLOW_PRODUCTIVITY_STRATEGY(
            "Workflow Productivity Strategy",
            "Ranks tasks and interviews using SLA deadlines, blocker severity, and business priority."
    ),
    PROFESSIONAL_GRAPH_STRATEGY(
            "Professional Graph Strategy",
            "Ranks companies and network peers using mutual graph connectivity and industry affinity."
    ),
    CAREER_DEVELOPMENT_STRATEGY(
            "Career Development Strategy",
            "Ranks skill gaps and learning actions based on market frequency and career impact."
    ),
    UNIFIED_CROSS_FAMILY_STRATEGY(
            "Unified Cross-Family Strategy",
            "Calibrated multi-family meta-ranking for composite dashboards without raw score conflation."
    );

    private final String displayName;
    private final String description;

    RankingStrategyType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    @JsonCreator
    public static RankingStrategyType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (RankingStrategyType type : RankingStrategyType.values()) {
            if (type.name().equalsIgnoreCase(clean) || type.displayName.equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown ranking strategy type: " + value +
                ". Permitted: " + Arrays.toString(RankingStrategyType.values()));
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
