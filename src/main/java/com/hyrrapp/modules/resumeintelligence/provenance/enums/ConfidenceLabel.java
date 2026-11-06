package com.hyrrapp.modules.resumeintelligence.provenance.enums;

/**
 * Human-readable label for deterministic confidence score.
 */
public enum ConfidenceLabel {
    HIGH,          // 80 - 100
    MODERATE,      // 50 - 79
    LOW,           // 1 - 49
    NOT_ASSESSED;  // 0 / unassessed

    public static ConfidenceLabel fromScore(Integer score) {
        if (score == null || score <= 0) {
            return NOT_ASSESSED;
        }
        if (score >= 80) {
            return HIGH;
        }
        if (score >= 50) {
            return MODERATE;
        }
        return LOW;
    }
}

