package com.hyrrapp.modules.jobs.responsiveness.enums;

/**
 * Module 38: Canonical evidence sufficiency classification.
 * Distinct from formal statistical confidence intervals.
 * Represents empirical sample adequacy for descriptive metric presentation.
 */
public enum ResponsivenessEvidenceSufficiency {
    NO_DATA("No Usable Evidence", "No candidate applications have been processed in the observation window."),
    INSUFFICIENT_EVIDENCE("Insufficient Evidence", "Fewer than 3 applications observed; insufficient to publish reliable performance statistics."),
    LIMITED_EVIDENCE("Limited Evidence", "Based on 3 to 9 observed applications; subject to high variance, interpret with caution."),
    SUFFICIENT_EVIDENCE("Sufficient Evidence", "Based on 10 to 29 observed applications; adequate sample size for descriptive metrics."),
    HIGH_RELIABILITY("High Reliability", "Based on 30+ observed applications; robust statistical stability across multiple hiring cycles.");

    private final String label;
    private final String description;

    ResponsivenessEvidenceSufficiency(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public static ResponsivenessEvidenceSufficiency fromSampleCount(int sampleCount) {
        if (sampleCount <= 0) return NO_DATA;
        if (sampleCount < 3) return INSUFFICIENT_EVIDENCE;
        if (sampleCount < 10) return LIMITED_EVIDENCE;
        if (sampleCount < 30) return SUFFICIENT_EVIDENCE;
        return HIGH_RELIABILITY;
    }

    public boolean isPubliclyDisplayable() {
        return this != NO_DATA && this != INSUFFICIENT_EVIDENCE;
    }
}

