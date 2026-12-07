package com.hyrrapp.modules.billing.concurrency;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatPolicyEntity;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionConcurrencyServiceImpl implements SubscriptionConcurrencyService {

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final RefundRepository refundRepository;
    private final CompanySeatPolicyRepository seatPolicyRepository;
    private final CompanySeatAllocationRepository seatAllocationRepository;
    private final ConcurrencyConflictRegistry conflictRegistry;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, propagation = Propagation.REQUIRED)
    public SubscriptionEntity executeConcurrencySafeRenewal(
            Long subscriptionId,
            LocalDateTime expectedPeriodEnd,
            LocalDateTime newPeriodEnd,
            String workerId
    ) {
        log.info("[Module 36 Concurrency] Claiming renewal for subscriptionId={}, worker={}", subscriptionId, workerId);

        // Acquire PESSIMISTIC_WRITE lock on subscription entity
        SubscriptionEntity subscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        // Invariant: Verify if period has already been advanced by another concurrent worker
        if (subscription.getCurrentPeriodEnd() != null && expectedPeriodEnd != null
                && subscription.getCurrentPeriodEnd().isAfter(expectedPeriodEnd)) {
            conflictRegistry.recordRenewalSuppressed(
                    subscriptionId,
                    "Subscription currentPeriodEnd (" + subscription.getCurrentPeriodEnd()
                            + ") is already past expected " + expectedPeriodEnd + ". Renewal suppressed."
            );
            log.warn("[Module 36 Concurrency] Duplicate renewal suppressed for subscriptionId={}, currentPeriodEnd={}",
                    subscriptionId, subscription.getCurrentPeriodEnd());
            return subscription;
        }

        // Advance billing period atomically within lock
        LocalDateTime periodStart = subscription.getCurrentPeriodEnd() != null ?
                subscription.getCurrentPeriodEnd() : expectedPeriodEnd;
        subscription.setCurrentPeriodStart(periodStart);
        subscription.setCurrentPeriodEnd(newPeriodEnd);
        subscription.setNextBillingDate(newPeriodEnd);
        subscription.setRenewalDate(newPeriodEnd);
        subscription.setLastSuccessfulRenewalDate(LocalDateTime.now());

        SubscriptionEntity updated = subscriptionRepository.save(subscription);
        log.info("[Module 36 Concurrency] Renewal advanced successfully for subscriptionId={}, newPeriodEnd={}",
                subscriptionId, newPeriodEnd);
        return updated;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, propagation = Propagation.REQUIRED)
    public boolean executeConcurrencySafeRefund(
            Long transactionId,
            BigDecimal refundAmount,
            String reason,
            String idempotencyKey
    ) {
        log.info("[Module 36 Concurrency] Initiating safe refund check for txId={}, amount={}", transactionId, refundAmount);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            if (refundRepository.findByTransactionIdAndIdempotencyKey(transactionId, idempotencyKey).isPresent()) {
                conflictRegistry.recordIdempotencyReplay(
                        idempotencyKey,
                        "Refund request replayed with idempotency key: " + idempotencyKey
                );
                log.info("[Module 36 Concurrency] Refund idempotency key replay: {}", idempotencyKey);
                return true;
            }
        }

        // Acquire PESSIMISTIC_WRITE lock on transaction to serialize concurrent refund requests
        PaymentTransactionEntity tx = paymentTransactionRepository.findByIdForUpdate(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found: " + transactionId));

        BigDecimal alreadyRefunded = refundRepository.sumRefundsForTransaction(transactionId);
        if (alreadyRefunded == null) {
            alreadyRefunded = BigDecimal.ZERO;
        }

        BigDecimal authorizedAmount = tx.getAmount() != null ? tx.getAmount() : BigDecimal.ZERO;
        BigDecimal proposedTotal = alreadyRefunded.add(refundAmount);

        // Invariant: Total refunds cannot exceed transaction authorized amount
        if (proposedTotal.compareTo(authorizedAmount) > 0) {
            String details = String.format("Proposed total refunds %s would exceed transaction amount %s (already refunded: %s)",
                    proposedTotal, authorizedAmount, alreadyRefunded);
            conflictRegistry.recordRefundPrevented(transactionId, details);
            log.warn("[Module 36 Concurrency] Double refund prevented for txId={}: {}", transactionId, details);
            throw new BusinessException(ErrorCode.BUSINESS_RULE_VIOLATION, "Refund would exceed authorized transaction amount");
        }

        // Create reserved refund record within transaction boundary
        String refundNo = "REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RefundEntity refund = RefundEntity.builder()
                .refundNo(refundNo)
                .transactionId(transactionId)
                .transactionNo(tx.getTransactionNo())
                .billingAccountId(tx.getBillingAccountId())
                .subscriptionId(tx.getSubscriptionId())
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType())
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .amount(refundAmount)
                .requestedAmount(refundAmount)
                .currency(tx.getCurrency() != null ? tx.getCurrency() : "INR")
                .reason(reason != null ? reason : "Concurrency-safe automated refund")
                .status(RefundStatus.REQUESTED)
                .idempotencyKey(idempotencyKey)
                .build();

        refundRepository.save(refund);
        log.info("[Module 36 Concurrency] Refund reserved successfully with refundNo={}, txId={}", refundNo, transactionId);
        return true;
    }

    @Override
    public SubscriptionEntity executeOptimisticSubscriptionUpdate(
            Long subscriptionId,
            Consumer<SubscriptionEntity> updateAction,
            int maxRetries
    ) {
        int attempt = 0;
        int retries = Math.max(1, maxRetries);

        while (true) {
            attempt++;
            try {
                return applyUpdateInTransaction(subscriptionId, updateAction);
            } catch (ObjectOptimisticLockingFailureException | OptimisticLockException ex) {
                conflictRegistry.recordOptimisticConflict(
                        "SUBSCRIPTION",
                        String.valueOf(subscriptionId),
                        "Optimistic lock conflict on attempt " + attempt + " of " + retries
                );
                log.warn("[Module 36 Concurrency] Optimistic lock conflict on subscriptionId={} (attempt {}/{})",
                        subscriptionId, attempt, retries);

                if (attempt >= retries) {
                    log.error("[Module 36 Concurrency] Max optimistic retries exceeded for subscriptionId={}", subscriptionId);
                    throw ex;
                }

                try {
                    // Exponential backoff with bounded cap
                    long sleepMs = Math.min(50L * (1L << (attempt - 1)), 400L);
                    Thread.sleep(sleepMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected SubscriptionEntity applyUpdateInTransaction(Long subscriptionId, Consumer<SubscriptionEntity> updateAction) {
        SubscriptionEntity entity = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));
        updateAction.accept(entity);
        return subscriptionRepository.saveAndFlush(entity);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, propagation = Propagation.REQUIRED)
    public boolean executeConcurrencySafeSeatAllocation(Long companyId, Long memberId, Long userId) {
        log.info("[Module 36 Concurrency] Validating seat allocation for companyId={}, memberId={}", companyId, memberId);

        // Serialize capacity checks via pessimistic write lock on policy
        CompanySeatPolicyEntity policy = seatPolicyRepository.findByCompanyIdForUpdate(companyId)
                .orElse(null);

        long activeAllocations = seatAllocationRepository.countActiveAllocationsByCompanyId(companyId);
        int seatLimit = policy != null && policy.getCustomSeatLimit() != null ? policy.getCustomSeatLimit() : 10;
        boolean allowOverAllocation = policy != null && policy.isAllowOverAllocation();

        if (!allowOverAllocation && activeAllocations >= seatLimit) {
            conflictRegistry.recordSeatConflict(
                    companyId,
                    "Active allocations (" + activeAllocations + ") reached or exceeded limit (" + seatLimit + ")"
            );
            log.warn("[Module 36 Concurrency] Seat allocation rejected for companyId={}: capacity reached ({}/{})",
                    companyId, activeAllocations, seatLimit);
            throw new BusinessException(ErrorCode.BUSINESS_RULE_VIOLATION, "Seat limit reached for company: " + companyId);
        }

        return true;
    }

    @Override
    public ConcurrencyDiagnosticsDto getDiagnostics() {
        return conflictRegistry.getSnapshot();
    }

    @Override
    public void resetDiagnostics() {
        conflictRegistry.reset();
    }
}
