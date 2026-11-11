package com.hyrrapp.modules.referral.credits.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.Optional;

/**
 * Supported billable and quota-governed Resume Intelligence & Profile Enrichment operations (Module 68).
 */
@Getter
public enum ResumeCreditOperationType {
    RESUME_STANDARD_PARSE(
            RedeemableFeatureType.RESUME_PARSING_QUOTA,
            "RESUME_STANDARD_PARSE",
            "Standard 12-Stage Resume Parsing Pipeline",
            true
    ),
    RESUME_REPARSE_VERSION(
            RedeemableFeatureType.RESUME_PARSING_QUOTA,
            "RESUME_REPARSE_VERSION",
            "Resume Version Reprocessing Pipeline",
            true
    ),
    PROFILE_ENRICHMENT(
            RedeemableFeatureType.PROFILE_ENRICHMENT,
            "PROFILE_ENRICHMENT",
            "Candidate Profile Auto-Enrichment",
            false
    ),
    RESUME_INTELLIGENCE_DEEP_INSIGHTS(
            RedeemableFeatureType.RESUME_INTELLIGENCE_INSIGHTS,
            "RESUME_INTELLIGENCE_DEEP_INSIGHTS",
            "Resume Job-Requirement Alignment & Deep Intelligence Insights",
            false
    );

    private final RedeemableFeatureType featureType;
    private final String defaultFeatureCode;
    private final String displayName;
    private final boolean asyncPipelineOperation;

    ResumeCreditOperationType(
            RedeemableFeatureType featureType,
            String defaultFeatureCode,
            String displayName,
            boolean asyncPipelineOperation
    ) {
        this.featureType = featureType;
        this.defaultFeatureCode = defaultFeatureCode;
        this.displayName = displayName;
        this.asyncPipelineOperation = asyncPipelineOperation;
    }

    public static Optional<ResumeCreditOperationType> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(op -> op.name().equalsIgnoreCase(normalized)
                        || op.defaultFeatureCode.equalsIgnoreCase(normalized))
                .findFirst();
    }
}

