package com.hyrrapp.modules.referral.workers.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when a background worker attempts to complete or update a task lease whose
 * ownership has lapsed or whose fencing token has been incremented by a newer worker.
 * Prevents stale workers from corrupting authoritative database state (Module 93).
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class StaleWorkerClaimException extends RuntimeException {

    private final String taskKey;
    private final Long attemptedFencingToken;
    private final Long currentFencingToken;

    public StaleWorkerClaimException(String taskKey, Long attemptedFencingToken, Long currentFencingToken) {
        super(String.format("Fencing violation on task '%s': attempted token %d is stale (authoritative token: %d). Stale worker write rejected.",
                taskKey, attemptedFencingToken, currentFencingToken));
        this.taskKey = taskKey;
        this.attemptedFencingToken = attemptedFencingToken;
        this.currentFencingToken = currentFencingToken;
    }

    public String getTaskKey() {
        return taskKey;
    }

    public Long getAttemptedFencingToken() {
        return attemptedFencingToken;
    }

    public Long getCurrentFencingToken() {
        return currentFencingToken;
    }
}

