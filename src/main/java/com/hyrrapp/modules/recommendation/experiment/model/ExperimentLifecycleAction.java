package com.hyrrapp.modules.recommendation.experiment.model;

/**
 * Valid lifecycle actions that can be triggered on an experiment.
 */
public enum ExperimentLifecycleAction {
    PREPARE,
    ACTIVATE,
    PAUSE,
    RESUME,
    COMPLETE,
    CANCEL,
    ARCHIVE,
    ROLLBACK
}
