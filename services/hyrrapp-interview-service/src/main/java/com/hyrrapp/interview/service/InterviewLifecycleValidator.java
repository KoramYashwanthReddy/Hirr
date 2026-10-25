package com.hyrrapp.interview.service;

import com.hyrrapp.interview.entity.InterviewStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class InterviewLifecycleValidator {

    private static final Map<InterviewStatus, Set<InterviewStatus>> ALLOWED_TRANSITIONS = Map.of(
            InterviewStatus.DRAFT, Set.of(
                    InterviewStatus.SCHEDULED,
                    InterviewStatus.CANCELLED
            ),
            InterviewStatus.SCHEDULED, Set.of(
                    InterviewStatus.CONFIRMED,
                    InterviewStatus.RESCHEDULED,
                    InterviewStatus.IN_PROGRESS,
                    InterviewStatus.CANCELLED
            ),
            InterviewStatus.CONFIRMED, Set.of(
                    InterviewStatus.IN_PROGRESS,
                    InterviewStatus.RESCHEDULED,
                    InterviewStatus.CANCELLED,
                    InterviewStatus.NO_SHOW
            ),
            InterviewStatus.RESCHEDULED, Set.of(
                    InterviewStatus.CONFIRMED,
                    InterviewStatus.IN_PROGRESS,
                    InterviewStatus.RESCHEDULED,
                    InterviewStatus.CANCELLED,
                    InterviewStatus.NO_SHOW
            ),
            InterviewStatus.IN_PROGRESS, Set.of(
                    InterviewStatus.COMPLETED,
                    InterviewStatus.CANCELLED,
                    InterviewStatus.NO_SHOW
            ),
            InterviewStatus.COMPLETED, Set.of(), // Terminal state
            InterviewStatus.CANCELLED, Set.of(), // Terminal state
            InterviewStatus.NO_SHOW, Set.of(InterviewStatus.RESCHEDULED) // Can reschedule after no-show
    );

    public void validateTransition(InterviewStatus currentStatus, InterviewStatus targetStatus) {
        if (currentStatus == null || targetStatus == null) {
            throw new IllegalArgumentException("Current and target interview statuses must not be null");
        }

        if (currentStatus == targetStatus) {
            return;
        }

        Set<InterviewStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(targetStatus)) {
            throw new IllegalStateException(
                    String.format("Invalid interview status transition from %s to %s", currentStatus, targetStatus)
            );
        }
    }
}
