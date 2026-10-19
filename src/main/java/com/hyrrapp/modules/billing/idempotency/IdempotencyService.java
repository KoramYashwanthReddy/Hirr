package com.hyrrapp.modules.billing.idempotency;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Shared, durable idempotency service providing concurrency control, duplicate prevention,
 * request fingerprint conflict detection, distributed lease management, fencing tokens,
 * and safe recovery across all financial operations.
 */
public interface IdempotencyService {

    /**
     * Executes an operation idempotently using default 15-minute lease duration.
     */
    <T> T execute(String idempotencyKey,
                  String scope,
                  Long billingAccountId,
                  IdempotencyOperationType operationType,
                  Object requestPayload,
                  Class<T> responseClass,
                  Supplier<T> operation);

    /**
     * Executes an operation idempotently with explicit lease duration.
     */
    <T> T execute(String idempotencyKey,
                  String scope,
                  Long billingAccountId,
                  IdempotencyOperationType operationType,
                  Object requestPayload,
                  Class<T> responseClass,
                  Supplier<T> operation,
                  Duration leaseDuration);

    /**
     * Atomically claims or registers an operation for execution by a worker.
     * Returns the claimed record with an incremented fencingToken and lease expiration.
     */
    BillingIdempotencyEntity claimOperation(String idempotencyKey,
                                           String scope,
                                           Long billingAccountId,
                                           IdempotencyOperationType operationType,
                                           Object requestPayload,
                                           String workerId,
                                           Duration leaseDuration);

    /**
     * Extends the processing lease (heartbeat) for an active worker holding a valid fencing token.
     */
    void heartbeat(Long recordId, String workerId, Long fencingToken, Duration leaseExtension);

    /**
     * Marks an operation as waiting for an external provider result with a stable provider reference.
     */
    void markWaitingForExternalResult(Long recordId, String workerId, Long fencingToken, String providerOperationRef);

    /**
     * Safely finalizes a succeeded operation under fencing token validation.
     */
    void completeOperation(Long recordId, String workerId, Long fencingToken, Object result);

    /**
     * Records failure and determines retry or reconciliation requirements.
     */
    void failOperation(Long recordId, String workerId, Long fencingToken, Exception ex);

    /**
     * Scans and recovers stale expired leases across worker instances.
     * Operations exceeding maximum retry attempts or abandoned in WAITING_FOR_EXTERNAL_RESULT
     * are safely transitioned to RECONCILIATION_REQUIRED.
     */
    int recoverStaleOperations();

    /**
     * Finds an idempotency record by scope and key.
     */
    Optional<BillingIdempotencyEntity> findByScopeAndKey(String scope, String idempotencyKey);

    /**
     * Finds an idempotency record by internal record ID.
     */
    Optional<BillingIdempotencyEntity> findById(Long id);

    /**
     * Lists idempotency records with pagination and optional status/operation filters.
     */
    Page<BillingIdempotencyEntity> listRecords(IdempotencyRecordStatus status,
                                               IdempotencyOperationType operationType,
                                               String scope,
                                               Pageable pageable);

    /**
     * Authoritatively reconciles an ambiguous or unknown-outcome operation.
     */
    BillingIdempotencyEntity reconcile(Long recordId, String resolution, String actorEmail);

    /**
     * Retrieves live statistics regarding idempotency operations, conflicts caught,
     * duplicates prevented, and in-progress/unknown states.
     */
    Map<String, Object> getLiveStats();
}
