package com.hyrrapp.modules.jobs.handler;

import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import lombok.Builder;
import lombok.Getter;

import java.util.Collections;
import java.util.Map;

@Getter
@Builder
public class JobExecutionResult {
    private final boolean success;
    private final String message;
    private final ErrorCategory errorCategory;
    @Builder.Default
    private final Map<String, Object> outputData = Collections.emptyMap();

    public static JobExecutionResult success() {
        return JobExecutionResult.builder().success(true).message("Execution successful").build();
    }

    public static JobExecutionResult success(String message) {
        return JobExecutionResult.builder().success(true).message(message).build();
    }

    public static JobExecutionResult success(String message, Map<String, Object> outputData) {
        return JobExecutionResult.builder().success(true).message(message).outputData(outputData).build();
    }

    public static JobExecutionResult failure(String message, ErrorCategory errorCategory) {
        return JobExecutionResult.builder()
                .success(false)
                .message(message)
                .errorCategory(errorCategory != null ? errorCategory : ErrorCategory.UNKNOWN)
                .build();
    }

    public static JobExecutionResult transientFailure(String message) {
        return JobExecutionResult.builder()
                .success(false)
                .message(message)
                .errorCategory(ErrorCategory.TRANSIENT_NETWORK)
                .build();
    }

    public static JobExecutionResult permanentFailure(String message) {
        return JobExecutionResult.builder()
                .success(false)
                .message(message)
                .errorCategory(ErrorCategory.PERMANENT_INVALID_INPUT)
                .build();
    }
}
