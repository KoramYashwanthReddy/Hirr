package com.hyrrapp.modules.support.job.registry;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobExecutionResult {
    private boolean successful;
    private String errorCategory; // NONE, TIMEOUT, PROVIDER_UNAVAILABLE, RATE_LIMITED, INVALID_PAYLOAD, etc.
    private String safeErrorSummary;
    private boolean retryable;
    private Map<String, Object> outputMetadata;

    public static JobExecutionResult success(String message) {
        return JobExecutionResult.builder()
                .successful(true)
                .errorCategory("NONE")
                .safeErrorSummary(message)
                .retryable(false)
                .build();
    }

    public static JobExecutionResult retryableFailure(String category, String summary) {
        return JobExecutionResult.builder()
                .successful(false)
                .errorCategory(category)
                .safeErrorSummary(summary)
                .retryable(true)
                .build();
    }

    public static JobExecutionResult terminalFailure(String category, String summary) {
        return JobExecutionResult.builder()
                .successful(false)
                .errorCategory(category)
                .safeErrorSummary(summary)
                .retryable(false)
                .build();
    }
}

