package com.hyrrapp.modules.billing.concurrency;

import com.hyrrapp.modules.billing.entity.SubscriptionEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.function.Consumer;

/**
 * Service orchestrating concurrency-safe operations, short critical sections,
 * and database-level invariants across subscriptions, billing accounts, refunds, renewals, and seats.
 */
public interface SubscriptionConcurrencyService {

    /**
     * Concurrency-safe renewal advancement protected by PESSIMISTIC_WRITE lock on SubscriptionEntity.
     * Prevents competing background workers from claiming the same renewal period or creating duplicate invoices.
     */
    SubscriptionEntity executeConcurrencySafeRenewal(
            Long subscriptionId,
            LocalDateTime expectedPeriodEnd,
            LocalDateTime newPeriodEnd,
            String workerId
    );

    /**
     * Concurrency-safe refund balance enforcement protected by PESSIMISTIC_WRITE lock on PaymentTransactionEntity.
     * Serializes concurrent refund requests against the same parent transaction to prevent double refunds
     * or exceeding the transaction amount.
     */
    boolean executeConcurrencySafeRefund(
            Long transactionId,
            BigDecimal refundAmount,
            String reason,
            String idempotencyKey
    );

    /**
     * Concurrency-safe subscription entity update protected by Optimistic Locking (@Version)
     * with bounded retries and exponential backoff.
     */
    SubscriptionEntity executeOptimisticSubscriptionUpdate(
            Long subscriptionId,
            Consumer<SubscriptionEntity> updateAction,
            int maxRetries
    );

    /**
     * Concurrency-safe seat allocation protected by PESSIMISTIC_WRITE lock on CompanySeatPolicyEntity.
     * Guarantees capacity limits are never breached under race conditions.
     */
    boolean executeConcurrencySafeSeatAllocation(
            Long companyId,
            Long memberId,
            Long userId
    );

    /**
     * Retrieves aggregated concurrency diagnostics and conflict metrics.
     */
    ConcurrencyDiagnosticsDto getDiagnostics();

    /**
     * Clears tracked conflict metrics (for admin or testing teardown).
     */
    void resetDiagnostics();
}
