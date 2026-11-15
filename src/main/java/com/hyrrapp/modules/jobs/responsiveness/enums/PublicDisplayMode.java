package com.hyrrapp.modules.jobs.responsiveness.enums;

/**
 * Module 38: Centralized policy governing public presentation of responsiveness metrics.
 * Prevents misleading candidates with small, unrepresentative samples.
 */
public enum PublicDisplayMode {
    /**
     * Suppress median and average response metrics; display transparent insufficient data disclosure.
     */
    SUPPRESSED("Metrics Suppressed", "Sample size below minimum statistical threshold (<3)."),

    /**
     * Display verified metrics accompanied by prominent small-sample warning pill.
     */
    LIMITED_CAVEAT("Limited Sample Warning", "Sample size between 3 and 9 applications; interpret with caution."),

    /**
     * Fully display verified metrics with standard observation context.
     */
    FULL_DISPLAY("Full Metric Display", "Sample size 10+ applications; adequate empirical stability.");

    private final String label;
    private final String rationale;

    PublicDisplayMode(String label, String rationale) {
        this.label = label;
        this.rationale = rationale;
    }

    public String getLabel() {
        return label;
    }

    public String getRationale() {
        return rationale;
    }

    public static PublicDisplayMode fromSampleCount(int sampleCount) {
        if (sampleCount < 3) return SUPPRESSED;
        if (sampleCount < 10) return LIMITED_CAVEAT;
        return FULL_DISPLAY;
    }
}

