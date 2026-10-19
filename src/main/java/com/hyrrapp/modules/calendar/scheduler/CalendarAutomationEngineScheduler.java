package com.hyrrapp.modules.calendar.scheduler;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module 22 - Calendar Automation & Workflow Engine Scheduler.
 *
 * Automatically checks for time-based triggers:
 * 1. Overdue interview feedback (24h after completion with no notes)
 * 2. Follow-up due for recently concluded calendar events
 *
 * Emits domain events into the transactional event bus with idempotent keys
 * so that configured automation rules and webhooks are processed reliably.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CalendarAutomationEngineScheduler {

    private static final int BATCH_SIZE = 50;
    private final CalendarEventRepository calendarEventRepository;
    private final InterviewRepository interviewRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final DomainEventPublisher domainEventPublisher;

    // In-memory debounce set to avoid re-querying/re-emitting across tight scheduler loops
    private final Set<String> processedKeys = ConcurrentHashMap.newKeySet();

    private volatile LocalDateTime lastRun = LocalDateTime.now();

    public LocalDateTime getLastRun() {
        return lastRun;
    }

    @Scheduled(fixedDelayString = "${hyrrapp.calendar.automation.sweep-interval-ms:60000}")
    public void runAutomationSweeps() {
        try {
            int overdueFeedbackCount = sweepOverdueInterviewFeedback();
            int followupDueCount = sweepEndedEventsForFollowup();
            lastRun = LocalDateTime.now();
            if (overdueFeedbackCount > 0 || followupDueCount > 0) {
                log.info("Calendar automation sweep completed: {} overdue feedback events, {} followup due events",
                        overdueFeedbackCount, followupDueCount);
            }
        } catch (Exception ex) {
            log.error("Error running calendar automation sweep: {}", ex.getMessage(), ex);
        }
    }

    @Transactional
    public int sweepOverdueInterviewFeedback() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(24);
        List<Interview> overdueInterviews = interviewRepository.findInterviewsWithOverdueFeedback(
                cutoff, PageRequest.of(0, BATCH_SIZE));

        int emitted = 0;
        for (Interview interview : overdueInterviews) {
            String dedupeKey = "feedback-overdue-" + interview.getId();
            if (processedKeys.contains(dedupeKey)) {
                continue;
            }

            // Verify idempotency against outbox
            boolean alreadyPublished = outboxEventRepository.findAll().stream()
                    .anyMatch(e -> e.getEventType() == EventType.INTERVIEW_FEEDBACK_OVERDUE
                            && "Interview".equalsIgnoreCase(e.getAggregateType())
                            && interview.getId().equals(e.getAggregateId()));

            if (alreadyPublished) {
                processedKeys.add(dedupeKey);
                continue;
            }

            Long companyId = null;

            Long userId = interview.getInterviewer() != null ? interview.getInterviewer().getId() : null;
            if (userId == null && interview.getApplication() != null && interview.getApplication().getUser() != null) {
                userId = interview.getApplication().getUser().getId();
            }

            Map<String, Object> payload = new HashMap<>();
            payload.put("interviewId", interview.getId());
            payload.put("companyId", companyId != null ? companyId : -1L);
            payload.put("applicationId", interview.getApplication() != null ? interview.getApplication().getId() : null);
            payload.put("interviewerName", interview.getInterviewerName());
            payload.put("interviewerEmail", interview.getInterviewerEmail());
            payload.put("scheduledAt", interview.getScheduledAt() != null ? interview.getScheduledAt().toString() : null);
            payload.put("durationMinutes", interview.getDurationMinutes());
            payload.put("round", interview.getRound() != null ? interview.getRound().name() : null);
            payload.put("interviewStatus", interview.getStatus().name());

            domainEventPublisher.publish(DomainEvent.builder()
                    .eventType(EventType.INTERVIEW_FEEDBACK_OVERDUE)
                    .aggregateType("Interview")
                    .aggregateId(interview.getId())
                    .userId(userId)
                    .payload(payload)
                    .build());

            processedKeys.add(dedupeKey);
            emitted++;
            log.info("Emitted INTERVIEW_FEEDBACK_OVERDUE for interview ID {}", interview.getId());
        }
        return emitted;
    }

    @Transactional
    public int sweepEndedEventsForFollowup() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusMinutes(1); // ended at least 1 min ago
        LocalDateTime windowStart = now.minusHours(2); // ended within the last 2 hours

        List<CalendarEvent> endedEvents = calendarEventRepository.findRecentEndedEventsForFollowup(
                cutoff, windowStart, PageRequest.of(0, BATCH_SIZE));

        int emitted = 0;
        for (CalendarEvent event : endedEvents) {
            String dedupeKey = "followup-due-event-" + event.getId();
            if (processedKeys.contains(dedupeKey)) {
                continue;
            }

            boolean alreadyPublished = outboxEventRepository.findAll().stream()
                    .anyMatch(e -> e.getEventType() == EventType.CALENDAR_FOLLOWUP_DUE
                            && "CalendarEvent".equalsIgnoreCase(e.getAggregateType())
                            && event.getId().equals(e.getAggregateId()));

            if (alreadyPublished) {
                processedKeys.add(dedupeKey);
                continue;
            }

            Long companyId = (event.getCalendar() != null && event.getCalendar().getCompany() != null)
                    ? event.getCalendar().getCompany().getId() : null;
            Long userId = event.getCreatedBy() != null ? event.getCreatedBy().getId() : null;

            Map<String, Object> payload = new HashMap<>();
            payload.put("eventId", event.getId());
            payload.put("title", event.getTitle());
            payload.put("companyId", companyId != null ? companyId : -1L);
            payload.put("calendarId", event.getCalendar() != null ? event.getCalendar().getId() : null);
            payload.put("startTime", event.getStartTime() != null ? event.getStartTime().toString() : null);
            payload.put("endTime", event.getEndTime() != null ? event.getEndTime().toString() : null);
            payload.put("eventType", event.getEventType() != null ? event.getEventType().name() : null);
            payload.put("location", event.getLocation());

            domainEventPublisher.publish(DomainEvent.builder()
                    .eventType(EventType.CALENDAR_FOLLOWUP_DUE)
                    .aggregateType("CalendarEvent")
                    .aggregateId(event.getId())
                    .userId(userId)
                    .payload(payload)
                    .build());

            processedKeys.add(dedupeKey);
            emitted++;
            log.info("Emitted CALENDAR_FOLLOWUP_DUE for event ID {}", event.getId());
        }
        return emitted;
    }
}
