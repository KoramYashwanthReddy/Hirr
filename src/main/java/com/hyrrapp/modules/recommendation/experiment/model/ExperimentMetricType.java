package com.hyrrapp.modules.recommendation.experiment.model;

/**
 * Metric types supported for evaluating recommendation experiment variants.
 */
public enum ExperimentMetricType {
    CLICK_THROUGH_RATE,
    APPLICATION_RATE,
    SAVE_RATE,
    DISMISSAL_RATE,
    HIRE_RATE,
    NDCG_AT_K,
    MEAN_RECIPROCAL_RANK,
    RELEVANCE_SCORE
}
