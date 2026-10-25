package com.hyrrapp.common.saga;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.util.Collections;
import java.util.Map;

/**
 * Outcome of executing a forward Saga step (Module 17).
 */
@Getter
@ToString
@Builder
public class SagaStepResult {

    private final boolean success;
    private final String failureReason;
    private final boolean retryable;
    @Builder.Default
    private final Map<String, Object> outputData = Collections.emptyMap();

    public static SagaStepResult success() {
        return SagaStepResult.builder().success(true).build();
    }

    public static SagaStepResult success(Map<String, Object> outputData) {
        return SagaStepResult.builder()
                .success(true)
                .outputData(outputData != null ? outputData : Collections.emptyMap())
                .build();
    }

    public static SagaStepResult failure(String failureReason, boolean retryable) {
        return SagaStepResult.builder()
                .success(false)
                .failureReason(failureReason)
                .retryable(retryable)
                .build();
    }

    public static SagaStepResult fatal(String failureReason) {
        return failure(failureReason, false);
    }
}
