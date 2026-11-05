package com.hyrrapp.search.comparison;

/**
 * Standardized evaluation dimensions for multi-candidate search result comparison (Module 70).
 */
public enum ComparisonEvaluationDimension {
    REQUIRED_SKILLS("Required Skills"),
    PREFERRED_SKILLS("Preferred Skills"),
    TOTAL_EXPERIENCE("Total Experience"),
    RELEVANT_EXPERIENCE("Relevant Experience"),
    EDUCATION("Educational Qualifications"),
    CERTIFICATIONS("Certifications"),
    ELIGIBILITY("Eligibility & Compliance"),
    COMPETENCY_COVERAGE("Competency Coverage"),
    MATCH_SCORE("Evidence-Based Match Score");

    private final String displayName;

    ComparisonEvaluationDimension(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}

