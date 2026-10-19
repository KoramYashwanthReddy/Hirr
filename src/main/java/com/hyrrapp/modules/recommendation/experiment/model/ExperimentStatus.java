package com.hyrrapp.modules.recommendation.experiment.model;

/**
 * Lifecycle states for recommendation experiments.
 */
public enum ExperimentStatus {
    DRAFT,
    READY,
    RUNNING,
    PAUSED,
    COMPLETED,
    CANCELLED,
    ARCHIVED;

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED || this == ARCHIVED;
    }

    public boolean canAcceptTraffic() {
        return this == RUNNING;
    }
}
