package com.hyrrapp.jobs.exception;

import lombok.Getter;

@Getter
public class JobPostingQuotaExceededException extends RuntimeException {

    private final String feature;
    private final int currentUsage;
    private final int limit;

    public JobPostingQuotaExceededException(String feature, int currentUsage, int limit, String message) {
        super(message);
        this.feature = feature;
        this.currentUsage = currentUsage;
        this.limit = limit;
    }
}
