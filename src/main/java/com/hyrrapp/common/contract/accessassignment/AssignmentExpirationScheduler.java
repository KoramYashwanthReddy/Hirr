package com.hyrrapp.common.contract.accessassignment;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Converts elapsed active assignments into terminal EXPIRED state with durable invalidation events. */
@Component
@RequiredArgsConstructor
class AssignmentExpirationScheduler {
    private final AccessAssignmentService assignments;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.assignment-expiration.poll-ms:60000}")
    void expireElapsedAssignments() {
        Instant now = Instant.now();
        assignments.activateDueAssignments(now);
        assignments.expireDueAssignments(now);
    }
}
