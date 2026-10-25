package com.hyrrapp.common.saga;

import java.util.List;

/**
 * Declares the structure, steps, and context type for an executable Saga workflow (Module 17).
 *
 * @param <C> Strongly typed workflow context object
 */
public interface SagaDefinition<C> {

    /**
     * Unique business type identifier for this Saga (e.g. "COMPANY_ONBOARDING_SAGA").
     */
    String getSagaType();

    /**
     * Immutable definition version number for backward-compatible evolution.
     */
    default int getVersion() {
        return 1;
    }

    /**
     * Ordered sequence of participant steps to execute.
     */
    List<SagaStep<C>> getSteps();

    /**
     * Context class type for JSON serialization and deserialization.
     */
    Class<C> getContextClass();
}
