package com.hyrrapp.modules.eventbus;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Module 22 - Internal Event Bus and Integration Triggers.
 *
 * Provides inspection capabilities over the shared internal event bus.
 * Does NOT implement a new delivery engine, a new outbox, or duplicate any
 * Module 18-21 processing logic. Routes all reads to existing infrastructure
 * and enforces owner isolation at every query boundary.
 *
 * Delivery guarantee: at-least-once. Duplicate processing is guarded by
 * idempotency checks in EventProcessorImpl and WebhookDeliveryEnqueuerImpl.
 * Exactly-once external delivery is not guaranteed and is not claimed.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventBusService {

    /** Supported event types for webhook subscriptions. */
    static final Set<EventType> WEBHOOK_SUPPORTED = Set.of(
            EventType.USER_REGISTERED,
            EventType.PASSWORD_RESET_REQUESTED,
            EventType.APPLICATION_CREATED,
            EventType.APPLICATION_SUBMITTED,
            EventType.APPLICATION_STATUS_CHANGED,
            EventType.STAGE_CHANGED,
            EventType.INTERVIEW_CREATED,
            EventType.INTERVIEW_RESCHEDULED,
            EventType.INTERVIEW_CANCELLED,
            EventType.INTERVIEW_COMPLETED,
            EventType.INTERVIEW_NO_SHOW,
            EventType.INTERVIEW_REMINDER_DUE,
            EventType.INTERVIEW_FEEDBACK_OVERDUE,
            EventType.INTERVIEW_FOLLOWUP_REQUIRED,
            EventType.CALENDAR_EVENT_CREATED,
            EventType.CALENDAR_EVENT_UPDATED,
            EventType.CALENDAR_EVENT_RESCHEDULED,
            EventType.CALENDAR_EVENT_CANCELLED,
            EventType.CALENDAR_EVENT_DELETED,
            EventType.CALENDAR_PARTICIPANT_ADDED,
            EventType.CALENDAR_PARTICIPANT_REMOVED,
            EventType.CALENDAR_INVITATION_ACCEPTED,
            EventType.CALENDAR_INVITATION_DECLINED,
            EventType.CALENDAR_REMINDER_DUE,
            EventType.CALENDAR_FOLLOWUP_DUE,
            EventType.CALENDAR_SYNC_FAILED,
            EventType.CALENDAR_SYNC_CONFLICT_DETECTED
    );

    /** Supported event types for workflow automation triggers. */
    static final Set<EventType> WORKFLOW_SUPPORTED = Set.of(
            EventType.APPLICATION_CREATED,
            EventType.APPLICATION_STATUS_CHANGED,
            EventType.INTERVIEW_CREATED,
            EventType.INTERVIEW_RESCHEDULED,
            EventType.INTERVIEW_CANCELLED,
            EventType.INTERVIEW_COMPLETED,
            EventType.INTERVIEW_NO_SHOW,
            EventType.INTERVIEW_REMINDER_DUE,
            EventType.INTERVIEW_FEEDBACK_OVERDUE,
            EventType.INTERVIEW_FOLLOWUP_REQUIRED,
            EventType.CALENDAR_EVENT_CREATED,
            EventType.CALENDAR_EVENT_UPDATED,
            EventType.CALENDAR_EVENT_RESCHEDULED,
            EventType.CALENDAR_EVENT_CANCELLED,
            EventType.CALENDAR_EVENT_DELETED,
            EventType.CALENDAR_PARTICIPANT_ADDED,
            EventType.CALENDAR_PARTICIPANT_REMOVED,
            EventType.CALENDAR_INVITATION_ACCEPTED,
            EventType.CALENDAR_INVITATION_DECLINED,
            EventType.CALENDAR_REMINDER_DUE,
            EventType.CALENDAR_FOLLOWUP_DUE,
            EventType.CALENDAR_SYNC_FAILED,
            EventType.CALENDAR_SYNC_CONFLICT_DETECTED
    );

    /** Internal-only types: never exposed as user-subscribable triggers. */
    static final Set<EventType> INTERNAL_ONLY = Set.of(
            EventType.INACTIVITY,
            EventType.SCHEDULED,
            EventType.EXECUTION_FAILED,
            EventType.COMPANY_VERIFICATION_STATUS_CHANGED
    );

    private static final int MAX_PAGE_SIZE = 100;

    private final OutboxEventRepository outboxEventRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;

    // Event type catalog

    public List<EventTypeCatalogEntry> catalog() {
        return Arrays.stream(EventType.values())
                .map(t -> new EventTypeCatalogEntry(
                        t.name(),
                        displayName(t),
                        describeEventType(t),
                        WEBHOOK_SUPPORTED.contains(t),
                        WORKFLOW_SUPPORTED.contains(t),
                        INTERNAL_ONLY.contains(t)
                ))
                .sorted(Comparator.comparing(EventTypeCatalogEntry::name))
                .toList();
    }

    // User-scoped event history

    @Transactional(readOnly = true)
    public Page<EventHistoryEntry> eventHistory(UserPrincipal principal,
                                                EventType eventType,
                                                OutboxStatus status,
                                                int page, int size) {
        requirePrincipal(principal);
        int bounded = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int p = Math.max(page, 0);
        var pageable = PageRequest.of(p, bounded, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<OutboxEvent> results;
        if (eventType != null) {
            results = outboxEventRepository.findByUserIdAndEventTypeOrderByCreatedAtDesc(
                    principal.getId(), eventType, pageable);
        } else if (status != null) {
            results = outboxEventRepository.findByUserIdAndStatusOrderByCreatedAtDesc(
                    principal.getId(), status, pageable);
        } else {
            results = outboxEventRepository.findByUserIdOrderByCreatedAtDesc(
                    principal.getId(), pageable);
        }
        return results.map(EventHistoryEntry::from);
    }

    @Transactional(readOnly = true)
    public EventHistoryEntry getEventDetail(UserPrincipal principal, String eventId) {
        requirePrincipal(principal);
        OutboxEvent event = outboxEventRepository.findByEventIdAndUserId(eventId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        return EventHistoryEntry.from(event);
    }

    // Trigger execution results (owner-scoped)

    @Transactional(readOnly = true)
    public List<TriggerExecutionResult> triggerResults(UserPrincipal principal, String eventId) {
        requirePrincipal(principal);
        outboxEventRepository.findByEventIdAndUserId(eventId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        Set<Long> ownedRuleIds = automationRuleRepository
                .findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId())
                .stream().map(AutomationRule::getId).collect(Collectors.toSet());
        return automationExecutionRepository.findByEventIdOrderByCreatedAtDesc(eventId)
                .stream()
                .filter(e -> ownedRuleIds.contains(e.getRuleId()))
                .map(this::toTriggerResult)
                .toList();
    }

    // Trigger summary

    @Transactional(readOnly = true)
    public TriggerSummary triggerSummary(UserPrincipal principal) {
        requirePrincipal(principal);
        List<AutomationRule> userWorkflows = automationRuleRepository
                .findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId());
        long active = userWorkflows.stream().filter(r -> "ACTIVE".equalsIgnoreCase(r.getStatus())).count();
        long paused = userWorkflows.stream()
                .filter(r -> r.getStatus() != null && !"ACTIVE".equalsIgnoreCase(r.getStatus())
                        && !"ARCHIVED".equalsIgnoreCase(r.getStatus())).count();
        Set<String> triggerTypes = userWorkflows.stream()
                .map(r -> r.getEventType() != null ? r.getEventType().name() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        return new TriggerSummary(userWorkflows.size(), active, paused, triggerTypes);
    }

    // Internal helpers

    private TriggerExecutionResult toTriggerResult(AutomationExecution exec) {
        String safeFailure = exec.getFailureReason() == null ? null
                : exec.getFailureReason().substring(0, Math.min(500, exec.getFailureReason().length()));
        return new TriggerExecutionResult(
                exec.getId(),
                exec.getEventId(),
                exec.getRuleId(),
                exec.getActionType() != null ? exec.getActionType().name() : null,
                exec.getStatus() != null ? exec.getStatus().name() : null,
                exec.getAttemptCount(),
                exec.getStartedAt(),
                exec.getCompletedAt(),
                safeFailure,
                exec.getNextAttemptAt()
        );
    }

    private void requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication is required");
        }
    }

    private static String displayName(EventType t) {
        return Arrays.stream(t.name().split("_"))
                .map(s -> s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }

    private static String describeEventType(EventType t) {
        return switch (t) {
            case USER_REGISTERED -> "A new user completed registration.";
            case PASSWORD_RESET_REQUESTED -> "A user requested a password reset.";
            case APPLICATION_CREATED -> "A job application was created.";
            case APPLICATION_SUBMITTED -> "A job application was submitted.";
            case APPLICATION_STATUS_CHANGED -> "A job application status transitioned.";
            case STAGE_CHANGED -> "An application pipeline stage changed.";
            case INTERVIEW_CREATED -> "An interview was scheduled.";
            case INTERVIEW_RESCHEDULED -> "An interview was rescheduled.";
            case INTERVIEW_CANCELLED -> "An interview was cancelled.";
            case INTERVIEW_COMPLETED -> "An interview was completed.";
            case INTERVIEW_NO_SHOW -> "An interview participant did not attend.";
            case INTERVIEW_REMINDER_DUE -> "An interview reminder became due.";
            case INTERVIEW_FEEDBACK_OVERDUE -> "An interview feedback deadline has passed.";
            case INTERVIEW_FOLLOWUP_REQUIRED -> "An interview requires recruiter follow-up.";
            case INACTIVITY -> "An inactivity threshold was crossed (internal scheduler).";
            case SCHEDULED -> "A time-based scheduled trigger fired (internal).";
            case EXECUTION_FAILED -> "An automation execution reached terminal failure (internal).";
            case COMPANY_VERIFICATION_STATUS_CHANGED -> "A company verification status transitioned.";
            case CALENDAR_EVENT_CREATED -> "A calendar event was created.";
            case CALENDAR_EVENT_UPDATED -> "A calendar event was updated.";
            case CALENDAR_EVENT_RESCHEDULED -> "A calendar event was rescheduled.";
            case CALENDAR_EVENT_CANCELLED -> "A calendar event was cancelled.";
            case CALENDAR_EVENT_DELETED -> "A calendar event was deleted.";
            case CALENDAR_PARTICIPANT_ADDED -> "A participant was added to a calendar event.";
            case CALENDAR_PARTICIPANT_REMOVED -> "A participant was removed from a calendar event.";
            case CALENDAR_INVITATION_ACCEPTED -> "A participant accepted a calendar invitation.";
            case CALENDAR_INVITATION_DECLINED -> "A participant declined a calendar invitation.";
            case CALENDAR_REMINDER_DUE -> "A calendar event reminder became due.";
            case CALENDAR_FOLLOWUP_DUE -> "A calendar event follow-up is due.";
            case CALENDAR_SYNC_FAILED -> "An external calendar synchronization failed.";
            case CALENDAR_SYNC_CONFLICT_DETECTED -> "A calendar synchronization conflict was detected.";
            case JOB_POSTING_CREATED -> "A job posting was created.";
            case JOB_POSTING_PUBLISHED -> "A job posting was published.";
            case JOB_POSTING_UPDATED -> "A job posting was updated.";
            case JOB_POSTING_CLOSED -> "A job posting was closed.";
            case JOB_POSTING_DELETED -> "A job posting was deleted.";
            case CANDIDATE_SKILLS_UPDATED -> "A candidate updated their verified professional skills.";
            case USER_PROFILE_UPDATED -> "A user updated their profile attributes.";
            case RECOMMENDATION_FEEDBACK_RECORDED -> "A user recorded feedback on a recommendation.";
            case RECOMMENDATION_DISMISSED -> "A recommendation was dismissed.";
            case RECOMMENDATION_PREFERENCES_CHANGED -> "A user modified their recommendation preferences.";
            case RECOMMENDATION_REFRESH_REQUESTED -> "A recommendation refresh was requested.";
            default -> "A system domain event occurred.";
        };
    }

    // Value types

    public record EventTypeCatalogEntry(
            String name,
            String displayName,
            String description,
            boolean webhookSupported,
            boolean workflowSupported,
            boolean internalOnly
    ) {}

    public record EventHistoryEntry(
            Long id,
            String eventId,
            String eventType,
            String aggregateType,
            Long aggregateId,
            String status,
            int attemptCount,
            LocalDateTime occurredAt,
            LocalDateTime processedAt,
            String failureReason,
            LocalDateTime createdAt
    ) {
        static EventHistoryEntry from(OutboxEvent e) {
            String safeReason = e.getFailureReason() == null ? null
                    : e.getFailureReason().substring(0, Math.min(500, e.getFailureReason().length()));
            return new EventHistoryEntry(
                    e.getId(), e.getEventId(),
                    e.getEventType() != null ? e.getEventType().name() : null,
                    e.getAggregateType(), e.getAggregateId(),
                    e.getStatus() != null ? e.getStatus().name() : null,
                    e.getAttemptCount(), e.getOccurredAt(), e.getProcessedAt(),
                    safeReason, e.getCreatedAt()
            );
        }
    }

    public record TriggerExecutionResult(
            Long id,
            String eventId,
            Long ruleId,
            String actionType,
            String status,
            int attemptCount,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            String failureReason,
            LocalDateTime nextAttemptAt
    ) {}

    public record TriggerSummary(
            long totalWorkflows,
            long activeWorkflows,
            long pausedWorkflows,
            Set<String> subscribedTriggerTypes
    ) {}
}
