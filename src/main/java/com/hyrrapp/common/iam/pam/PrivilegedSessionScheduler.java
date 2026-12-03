package com.hyrrapp.common.iam.pam;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Lock-coordinated expiration processor for Module 44 privileged sessions.
 * Decision-time enforcement in PrivilegedAccessService remains independent of scheduler availability.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PrivilegedSessionScheduler {
    private final PrivilegedAccessService privilegedAccessService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.pam.poll-ms:30000}")
    public void expireElapsedSessions() {
        int expired = privilegedAccessService.processScheduledExpiration(Instant.now());
        if (expired > 0) {
            log.info("Expired {} elapsed privileged access sessions", expired);
        }
    }
}
