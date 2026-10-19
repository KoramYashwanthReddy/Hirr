package com.hyrrapp.modules.recommendation.analytics.model;

/**
 * Indicates statistical reliability and data completeness of measured analytics.
 * Strictly distinguishes between zero observations, insufficient sample size, and sufficient data.
 */
public enum SampleStatus {
    /**
     * Sufficient data points collected to draw statistically meaningful conclusions (N >= threshold).
     */
    SUFFICIENT,

    /**
     * Some data points recorded, but below the minimum statistical confidence threshold (1 <= N < threshold).
     * Must be interpreted with caution.
     */
    INSUFFICIENT_DATA,

    /**
     * Zero observations recorded in the selected window.
     */
    NO_OBSERVATIONS
}
