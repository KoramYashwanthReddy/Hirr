package com.hyrrapp.modules.recommendation.experiment.model;

/**
 * Result classification status for statistical evaluation of experiments.
 */
public enum ExperimentResultStatus {
    INSUFFICIENT_DATA,
    RUNNING,
    NO_CLEAR_DIFFERENCE,
    POSITIVE_SIGNAL,
    NEGATIVE_SIGNAL,
    GUARDRAIL_BREACH,
    EVALUATION_FAILED
}
