package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class DunningPolicyServiceImpl implements DunningPolicyService {

    private final BillingSettingRepository settingRepository;
    private final Random random = new Random();

    @Override
    public int getMaxAttempts() {
        return getIntSetting("dunning_max_retries", 3);
    }

    @Override
    public int getGracePeriodDays() {
        int grace = getIntSetting("dunning_grace_period_days", 0);
        if (grace <= 0) {
            grace = getIntSetting("default_grace_period", 7);
        }
        return grace;
    }

    @Override
    public int getCustomerRetryRateLimitMinutes() {
        return getIntSetting("dunning_customer_retry_rate_limit_minutes", 15);
    }

    @Override
    public LocalDateTime calculateNextRetryTime(int attemptCount, LocalDateTime fromTime) {
        if (fromTime == null) fromTime = LocalDateTime.now();

        int baseIntervalHours = getIntSetting("dunning_retry_interval_hours", 24);
        double backoffFactor = getDoubleSetting("dunning_backoff_factor", 2.0);

        // Exponential backoff: base * (backoffFactor ^ (attemptCount - 1))
        long exponent = Math.max(0, attemptCount - 1);
        long delayHours = (long) (baseIntervalHours * Math.pow(backoffFactor, exponent));

        // Max interval 168 hours (7 days)
        delayHours = Math.min(delayHours, 168);

        // Add 0-60 minutes jitter to prevent thunderous herd
        int jitterMinutes = random.nextInt(60);

        return fromTime.plusHours(delayHours).plusMinutes(jitterMinutes);
    }

    @Override
    public LocalDateTime calculateRecoveryDeadline(LocalDateTime firstFailedTime) {
        if (firstFailedTime == null) firstFailedTime = LocalDateTime.now();
        int graceDays = getGracePeriodDays();
        // Deadline is grace period days or at least 7 days
        return firstFailedTime.plusDays(Math.max(7, graceDays));
    }

    @Override
    public boolean isEligibleForAutomatedRetry(PaymentRecoveryCaseEntity recoveryCase, LocalDateTime now) {
        if (recoveryCase == null || recoveryCase.isTerminal()) {
            return false;
        }

        // Must be in a retryable state
        if (recoveryCase.getStatus() != RecoveryStatus.RETRY_SCHEDULED &&
            recoveryCase.getStatus() != RecoveryStatus.OPEN) {
            return false;
        }

        // Must not exceed max attempts
        if (recoveryCase.getAttemptCount() >= recoveryCase.getMaxAttempts()) {
            return false;
        }

        // Must not be past deadline
        if (recoveryCase.getRecoveryDeadline() != null && now.isAfter(recoveryCase.getRecoveryDeadline())) {
            return false;
        }

        // Must not require customer action
        if (Boolean.TRUE.equals(recoveryCase.getCustomerActionRequired())) {
            return false;
        }

        // Category must be retryable
        if (recoveryCase.getFailureCategory() != null && !recoveryCase.getFailureCategory().isRetryable()) {
            return false;
        }

        // Must not be currently locked by another worker
        if (recoveryCase.isLocked(now)) {
            return false;
        }

        // Must be due
        return recoveryCase.getNextRetryAt() == null || !now.isBefore(recoveryCase.getNextRetryAt());
    }

    @Override
    public boolean isCustomerRetryAllowed(PaymentRecoveryCaseEntity recoveryCase, LocalDateTime now) {
        if (recoveryCase == null || recoveryCase.isTerminal()) {
            return false;
        }

        // Must not be locked
        if (recoveryCase.isLocked(now)) {
            return false;
        }

        // Cannot be in unknown outcome without reconciliation
        if (recoveryCase.getStatus() == RecoveryStatus.OUTCOME_PENDING) {
            return false;
        }

        // Rate limit check: at least rateLimitMinutes since last attempt
        if (recoveryCase.getLastAttemptAt() != null) {
            int rateLimit = getCustomerRetryRateLimitMinutes();
            if (recoveryCase.getLastAttemptAt().plusMinutes(rateLimit).isAfter(now)) {
                return false;
            }
        }

        return true;
    }

    private int getIntSetting(String key, int defaultValue) {
        try {
            Optional<BillingSettingEntity> opt = settingRepository.findBySettingKey(key);
            if (opt.isPresent() && opt.get().getSettingValue() != null) {
                return Integer.parseInt(opt.get().getSettingValue().trim());
            }
        } catch (Exception ex) {
            log.warn("Failed to parse billing setting {}: {}", key, ex.getMessage());
        }
        return defaultValue;
    }

    private double getDoubleSetting(String key, double defaultValue) {
        try {
            Optional<BillingSettingEntity> opt = settingRepository.findBySettingKey(key);
            if (opt.isPresent() && opt.get().getSettingValue() != null) {
                return Double.parseDouble(opt.get().getSettingValue().trim());
            }
        } catch (Exception ex) {
            log.warn("Failed to parse billing setting {}: {}", key, ex.getMessage());
        }
        return defaultValue;
    }
}
