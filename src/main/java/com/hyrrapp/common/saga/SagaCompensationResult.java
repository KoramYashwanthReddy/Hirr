package com.hyrrapp.common.saga;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

/**
 * Outcome of executing a compensating Saga action (Module 17).
 */
@Getter
@ToString
@Builder
public class SagaCompensationResult {

    private final boolean success;
    private final String failureReason;
    private final boolean retryable;

    public static SagaCompensationResult success() {
        return SagaCompensationResult.builder().success(true).build();
    }

    public static SagaCompensationResult failure(String failureReason, boolean retryable) {
        return SagaCompensationResult.builder()
                .success(false)
                .failureReason(failureReason)
                .retryable(retryable)
                .build();
    }

    public static SagaCompensationResult fatal(String failureReason) {
        return failure(failureReason, false);
    }
}
