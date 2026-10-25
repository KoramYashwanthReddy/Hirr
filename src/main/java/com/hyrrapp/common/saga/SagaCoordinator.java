package com.hyrrapp.common.saga;

/**
 * Enterprise Saga Coordinator interface (Module 17).
 * Coordinates multi-step distributed workflows, local transactions, reverse-order compensation,
 * crash recovery, and multi-tenant context propagation.
 */
public interface SagaCoordinator {

    /**
     * Starts and persists a new Saga instance, then advances its steps.
     */
    <C> SagaInstance startSaga(String sagaType, C context, String tenantId, String correlationId, String initiator);

    /**
     * Advances forward execution of the specified Saga.
     */
    SagaInstance executeSaga(String sagaId);

    /**
     * Initiates reverse-order compensation for all completed compensatable steps.
     */
    SagaInstance compensateSaga(String sagaId, String reason);

    /**
     * Recovers expired worker leases and returns stalled Sagas to an actionable state.
     */
    int recoverStalledSagas();

    /**
     * Operator-triggered manual retry of a failed or stalled Saga.
     */
    SagaInstance retrySaga(String sagaId, String operatorEmail);

    /**
     * Operator-triggered manual cancellation of an eligible Saga.
     */
    SagaInstance cancelSaga(String sagaId, String operatorEmail, String reason);

    /**
     * Purges terminal completed/compensated Sagas older than the retention window.
     */
    int purgeCompletedSagas(int retentionDays);
}
