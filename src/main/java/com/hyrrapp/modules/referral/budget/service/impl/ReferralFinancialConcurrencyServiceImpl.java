package com.hyrrapp.modules.referral.budget.service.impl;

import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.dto.ReferralConcurrencyDiagnosticsDto;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialConcurrencyService;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralFinancialConcurrencyServiceImpl implements ReferralFinancialConcurrencyService {

    private final ReferralConcurrencyConflictRegistry conflictRegistry;

    @Override
    public <T> T executeWithOptimisticRetry(String resourceType, String resourceKey, Supplier<T> operation, int maxRetries) {
        int attempt = 0;
        int boundedRetries = Math.max(1, Math.min(maxRetries, 5));

        while (true) {
            attempt++;
            try {
                T result = operation.get();
                if (attempt > 1) {
                    conflictRegistry.recordOptimisticRetrySucceeded(resourceType, resourceKey);
                }
                return result;
            } catch (ObjectOptimisticLockingFailureException | OptimisticLockException ex) {
                conflictRegistry.recordOptimisticConflict(
                        resourceType,
                        resourceKey,
                        "Optimistic lock conflict on attempt " + attempt + " of " + boundedRetries + ": " + ex.getMessage()
                );
                log.warn("[Module 49 Concurrency] Optimistic conflict on {} key={} (attempt {}/{})",
                        resourceType, resourceKey, attempt, boundedRetries);

                if (attempt >= boundedRetries) {
                    conflictRegistry.recordOptimisticRetryExhausted(
                            resourceType,
                            resourceKey,
                            "Max optimistic retries (" + boundedRetries + ") exhausted: " + ex.getMessage()
                    );
                    throw ex;
                }

                backoff(attempt, ex);
            } catch (PessimisticLockingFailureException ex) {
                conflictRegistry.recordDeadlockSuppressed(
                        resourceType,
                        resourceKey,
                        "Lock acquisition / deadlock exception on attempt " + attempt + " of " + boundedRetries + ": " + ex.getMessage()
                );
                log.warn("[Module 49 Concurrency] Lock acquisition failure on {} key={} (attempt {}/{})",
                        resourceType, resourceKey, attempt, boundedRetries);

                if (attempt >= boundedRetries) {
                    throw ex;
                }

                backoff(attempt, ex);
            }
        }
    }

    private void backoff(int attempt, RuntimeException cause) {
        try {
            long sleepMs = Math.min(50L * (1L << (attempt - 1)), 400L);
            Thread.sleep(sleepMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw cause;
        }
    }

    @Override
    public ReferralConcurrencyDiagnosticsDto getDiagnostics() {
        return conflictRegistry.getDiagnostics();
    }

    @Override
    public void resetDiagnostics() {
        conflictRegistry.reset();
    }
}
