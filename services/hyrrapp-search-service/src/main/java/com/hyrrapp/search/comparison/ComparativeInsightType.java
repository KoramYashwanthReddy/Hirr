package com.hyrrapp.search.comparison;

/**
 * Classifications for deterministic comparative insights across candidate cohorts (Module 70).
 */
public enum ComparativeInsightType {
    SHARED_STRENGTH("Shared Strength"),
    UNIQUE_DIFFERENTIATOR("Unique Differentiator"),
    COMMON_GAP("Common Requirement Gap"),
    EXPERIENCE_ADVANTAGE("Experience Advantage"),
    DATA_GAP("Missing or Insufficient Data"),
    CERTIFICATION_VERIFIED("Verified Certification"),
    ELIGIBILITY_SUMMARY("Eligibility Assessment");

    private final String label;

    ComparativeInsightType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

