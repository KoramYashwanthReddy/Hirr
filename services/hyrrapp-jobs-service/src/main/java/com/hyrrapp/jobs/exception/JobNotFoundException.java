package com.hyrrapp.jobs.exception;

public class JobNotFoundException extends RuntimeException {
    public JobNotFoundException(String message) {
        super(message);
    }

    public JobNotFoundException(Long jobId) {
        super("Job posting not found with id: " + jobId);
    }
}
