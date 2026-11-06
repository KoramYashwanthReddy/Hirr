package com.hyrrapp.modules.resumeintelligence.quality.enums;

import lombok.Getter;

/**
 * Overall quality status label based on deterministic completeness evaluation.
 */
@Getter
public enum AssessmentStatus {
    COMPLETE("Complete", 85, 100),
    MOSTLY_COMPLETE("Mostly Complete", 70, 84),
    NEEDS_REVIEW("Needs Review", 50, 69),
    INSUFFICIENT_DATA("Insufficient Data", 0, 49);

    private final String displayName;
    private final int minScore;
    private final int maxScore;

    AssessmentStatus(String displayName, int minScore, int maxScore) {
        this.displayName = displayName;
        this.minScore = minScore;
        this.maxScore = maxScore;
    }

    public static AssessmentStatus fromScore(int score) {
        if (score >= 85) return COMPLETE;
        if (score >= 70) return MOSTLY_COMPLETE;
        if (score >= 50) return NEEDS_REVIEW;
        return INSUFFICIENT_DATA;
    }
}

