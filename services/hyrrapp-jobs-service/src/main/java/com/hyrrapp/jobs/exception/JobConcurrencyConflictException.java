package com.hyrrapp.jobs.exception;

public class JobConcurrencyConflictException extends RuntimeException {
    public JobConcurrencyConflictException(String message) {
        super(message);
    }

    public JobConcurrencyConflictException(Long jobId, Long currentVersion, Long expectedVersion) {
        super(String.format("Concurrency conflict on job %d: expected version %d but was %d. Please refresh and retry.",
                jobId, expectedVersion, currentVersion));
    }
}
