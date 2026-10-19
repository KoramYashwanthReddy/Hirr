package com.hyrrapp.modules.billing.dunning;

import java.time.LocalDateTime;

/**
 * Service defining and evaluating configurable retry and recovery policies.
 */
public interface DunningPolicyService {

    int getMaxAttempts();

    int getGracePeriodDays();

    int getCustomerRetryRateLimitMinutes();

    LocalDateTime calculateNextRetryTime(int attemptCount, LocalDateTime fromTime);

    LocalDateTime calculateRecoveryDeadline(LocalDateTime firstFailedTime);

    boolean isEligibleForAutomatedRetry(PaymentRecoveryCaseEntity recoveryCase, LocalDateTime now);

    boolean isCustomerRetryAllowed(PaymentRecoveryCaseEntity recoveryCase, LocalDateTime now);
}
