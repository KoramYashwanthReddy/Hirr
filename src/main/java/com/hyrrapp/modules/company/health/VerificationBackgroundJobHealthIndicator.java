package com.hyrrapp.modules.company.health;

import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.repository.VerificationBackgroundJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Health indicator for Company Verification Background Jobs and Queues (Module 29).
 * Reports UP under normal conditions, DEGRADED if jobs accumulate or oldest pending job exceeds SLA,
 * and DOWN if database or repository connectivity fails.
 */
@Slf4j
@Component("verificationBackgroundJobs")
@RequiredArgsConstructor
public class VerificationBackgroundJobHealthIndicator implements HealthIndicator {

    private final VerificationBackgroundJobRepository jobRepository;

    private static final long DEGRADED_OLDEST_PENDING_SECONDS = 900; // 15 minutes
    private static final long DEGRADED_DEAD_LETTER_THRESHOLD = 50;

    @Override
    public Health health() {
        try {
            long queued = jobRepository.countByStatus(VerificationJobStatus.QUEUED);
            long processing = jobRepository.countByStatus(VerificationJobStatus.PROCESSING);
            long retryWait = jobRepository.countByStatus(VerificationJobStatus.RETRY_WAIT);
            long deadLetters = jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED);

            Optional<LocalDateTime> oldestPending = jobRepository.findOldestPendingScheduledAt();
            Long oldestAgeSeconds = null;
            if (oldestPending.isPresent()) {
                oldestAgeSeconds = Math.max(0, Duration.between(oldestPending.get(), LocalDateTime.now()).getSeconds());
            }

            boolean isOldestStale = (oldestAgeSeconds != null && oldestAgeSeconds > DEGRADED_OLDEST_PENDING_SECONDS);
            boolean isDeadLetterHigh = (deadLetters >= DEGRADED_DEAD_LETTER_THRESHOLD);

            Health.Builder builder;
            if (isOldestStale || isDeadLetterHigh) {
                builder = Health.status("DEGRADED");
            } else {
                builder = Health.up();
            }

            return builder
                    .withDetail("queuedJobs", queued)
                    .withDetail("processingJobs", processing)
                    .withDetail("retryWaitJobs", retryWait)
                    .withDetail("deadLetterJobs", deadLetters)
                    .withDetail("oldestPendingSeconds", oldestAgeSeconds != null ? oldestAgeSeconds : 0)
                    .withDetail("queueHealth", (isOldestStale || isDeadLetterHigh) ? "DEGRADED" : "HEALTHY")
                    .build();

        } catch (Exception ex) {
            log.error("Verification background job health check failed: {}", ex.getMessage());
            return Health.down(ex)
                    .withDetail("error", "Database check failed for background jobs")
                    .build();
        }
    }
}
