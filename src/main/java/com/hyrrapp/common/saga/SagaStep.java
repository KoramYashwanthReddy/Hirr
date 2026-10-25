package com.hyrrapp.common.saga;

/**
 * Contract for an individual participant step in a distributed Saga workflow (Module 17).
 *
 * @param <C> Strongly typed workflow context object
 */
public interface SagaStep<C> {

    /**
     * Unique identifier for this step within the Saga definition.
     */
    String getStepName();

    /**
     * Executes the local business transaction for this step.
     * Must be idempotent based on the sagaId and stepName.
     */
    SagaStepResult execute(String sagaId, C context);

    /**
     * Declares whether this step supports automatic compensation.
     * Some steps (e.g., delivered emails or SMS) are irreversible and return false.
     */
    default boolean isCompensatable() {
        return true;
    }

    /**
     * Executes the business-aware compensating transaction restoring acceptable state.
     * Must be idempotent.
     */
    default SagaCompensationResult compensate(String sagaId, C context) {
        return SagaCompensationResult.success();
    }
}
