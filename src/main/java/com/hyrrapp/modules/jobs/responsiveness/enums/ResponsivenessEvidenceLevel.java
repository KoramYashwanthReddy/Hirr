package com.hyrrapp.modules.jobs.responsiveness.enums;

public enum ResponsivenessEvidenceLevel {
    INSUFFICIENT_DATA("Insufficient Historical Data", "Fewer than 3 observed applications; cannot establish representative statistics."),
    LOW_SAMPLE_SIZE("Low Sample Size", "Based on 3 to 9 observed applications in the observation window."),
    MODERATE_SAMPLE_SIZE("Moderate Reliability", "Based on 10 to 29 observed applications in the observation window."),
    HIGH_RELIABILITY("High Reliability", "Based on 30+ observed applications with verified recruitment responses.");

    private final String label;
    private final String description;

    ResponsivenessEvidenceLevel(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public static ResponsivenessEvidenceLevel fromSampleCount(int sampleCount) {
        if (sampleCount < 3) return INSUFFICIENT_DATA;
        if (sampleCount < 10) return LOW_SAMPLE_SIZE;
        if (sampleCount < 30) return MODERATE_SAMPLE_SIZE;
        return HIGH_RELIABILITY;
    }
}

