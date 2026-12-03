package com.hyrrapp.common.iam.temporal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Reliable, lock-coordinated scheduler for Module 43 temporal access lifecycle transitions.
 * Decision-time enforcement in TemporalAccessService and EffectivePermissionService remains
 * independent of scheduler availability.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TemporalAccessScheduler {
    private final TemporalAccessService temporalAccessService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.temporal-access.poll-ms:60000}")
    public void runLifecycleTick() {
        var result = temporalAccessService.processScheduledLifecycle(Instant.now());
        if (result.lockAcquired() && (result.activated() > 0 || result.expired() > 0 || result.remindersSent() > 0 || result.blockedOnActivation() > 0)) {
            log.info("Temporal access lifecycle tick: activated={}, expired={}, reminders={}, blocked={}",
                    result.activated(), result.expired(), result.remindersSent(), result.blockedOnActivation());
        }
    }
}
