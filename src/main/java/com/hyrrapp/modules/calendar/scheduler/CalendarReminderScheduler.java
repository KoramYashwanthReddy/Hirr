package com.hyrrapp.modules.calendar.scheduler;

import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class CalendarReminderScheduler {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' hh:mm a");
    private static final int BATCH_SIZE = 50;

    private final CalendarReminderRepository calendarReminderRepository;
    private final NotificationService notificationService;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    private volatile LocalDateTime lastExecutionTime = LocalDateTime.now();
    private volatile int consecutiveFailures = 0;

    public LocalDateTime getLastExecutionTime() {
        return lastExecutionTime;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    @Scheduled(fixedDelayString = "${hyrrapp.calendar.reminder.poll-interval-ms:15000}")
    @Transactional
    public void runScheduledReminderJob() {
        try {
            recoverStaleProcessingReminders();
            processReminders();
            lastExecutionTime = LocalDateTime.now();
            consecutiveFailures = 0;
        } catch (Exception ex) {
            consecutiveFailures++;
            log.error("Error in runScheduledReminderJob: {}", ex.getMessage());
        }
    }

    @Transactional
    public int recoverStaleProcessingReminders() {
        LocalDateTime staleThreshold = LocalDateTime.now().minusMinutes(5);
        List<CalendarReminder> stale = calendarReminderRepository.findStaleProcessingReminders(staleThreshold);
        if (stale == null || stale.isEmpty()) {
            return 0;
        }
        log.warn("Recovering {} stale reminders in PROCESSING status older than {}", stale.size(), staleThreshold);
        for (CalendarReminder reminder : stale) {
            reminder.setStatus(CalendarReminderStatus.RETRY_PENDING);
            reminder.setNextRetryAt(LocalDateTime.now());
            calendarReminderRepository.save(reminder);
        }
        return stale.size();
    }

    @Transactional
    public int processDueReminders() {
        recoverStaleProcessingReminders();
        int count = processReminders();
        lastExecutionTime = LocalDateTime.now();
        return count;
    }

    @Transactional
    public int processReminders() {
        lastExecutionTime = LocalDateTime.now();
        LocalDateTime now = LocalDateTime.now();
        List<CalendarReminder> dueReminders = calendarReminderRepository.findDueReminders(
                List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING),
                now,
                PageRequest.of(0, BATCH_SIZE)
        );

        if (dueReminders.isEmpty()) {
            return 0;
        }

        log.debug("Found {} due calendar reminders to process", dueReminders.size());
        int processedCount = 0;

        for (CalendarReminder reminder : dueReminders) {
            try {
                // Claim work
                reminder.setStatus(CalendarReminderStatus.PROCESSING);
                reminder.setLastAttemptAt(LocalDateTime.now());
                calendarReminderRepository.save(reminder);

                // Verify eligibility
                if (!isReminderEligible(reminder)) {
                    reminder.setStatus(CalendarReminderStatus.CANCELLED);
                    calendarReminderRepository.save(reminder);
                    continue;
                }

                deliverReminder(reminder);

                reminder.setStatus(CalendarReminderStatus.SENT);
                reminder.setSentAt(LocalDateTime.now());
                reminder.setErrorMessage(null);
                calendarReminderRepository.save(reminder);
                processedCount++;
                log.info("Successfully delivered calendar reminder ID {} to user ID {}", reminder.getId(), reminder.getUser().getId());

            } catch (Exception ex) {
                log.warn("Failed to deliver calendar reminder ID {}: {}", reminder.getId(), ex.getMessage());
                handleDeliveryFailure(reminder, ex.getMessage());
            }
        }

        return processedCount;
    }

    private boolean isReminderEligible(CalendarReminder reminder) {
        if (reminder.getEvent() != null) {
            CalendarEvent event = reminder.getEvent();
            if (event.getStatus() == CalendarEventStatus.CANCELLED) {
                log.debug("Reminder ID {} cancelled: Event ID {} is CANCELLED", reminder.getId(), event.getId());
                return false;
            }
            if (event.getVersion() != null && event.getVersion().intValue() > reminder.getScheduleVersion()) {
                log.debug("Reminder ID {} obsolete: Event ID {} version {} > reminder schedule version {}",
                        reminder.getId(), event.getId(), event.getVersion(), reminder.getScheduleVersion());
                return false;
            }
        }
        if (reminder.getInterview() != null) {
            Interview interview = reminder.getInterview();
            if (interview.getStatus() == InterviewStatus.CANCELLED || interview.getStatus() == InterviewStatus.COMPLETED) {
                log.debug("Reminder ID {} cancelled: Interview ID {} is {}", reminder.getId(), interview.getId(), interview.getStatus());
                return false;
            }
        }
        return true;
    }

    private void deliverReminder(CalendarReminder reminder) {
        String title;
        String message;
        NotificationType notifType;
        RelatedResourceType resourceType;
        Long resourceId;

        if (reminder.getEvent() != null) {
            CalendarEvent event = reminder.getEvent();
            String eventTitle = event.getTitle() != null ? event.getTitle() : "Event";
            String startFormatted = event.getStartTime() != null ? event.getStartTime().format(TIME_FORMATTER) : "soon";
            title = "Reminder: " + eventTitle;
            message = String.format("Reminder: Calendar event '%s' begins in %d minutes (%s).",
                    eventTitle, reminder.getReminderMinutesBefore(), startFormatted);
            if (event.getMeetingLink() != null && !event.getMeetingLink().isBlank()) {
                message += " Join: " + event.getMeetingLink();
            } else if (event.getLocation() != null && !event.getLocation().isBlank()) {
                message += " Location: " + event.getLocation();
            }
            notifType = NotificationType.CALENDAR_EVENT_REMINDER;
            resourceType = RelatedResourceType.CALENDAR_EVENT;
            resourceId = event.getId();
        } else if (reminder.getInterview() != null) {
            Interview interview = reminder.getInterview();
            String jobTitle = (interview.getApplication() != null && interview.getApplication().getJobTitle() != null)
                    ? interview.getApplication().getJobTitle() : "Interview";
            String startFormatted = interview.getScheduledAt() != null ? interview.getScheduledAt().format(TIME_FORMATTER) : "soon";
            title = "Interview Reminder: " + jobTitle;
            message = String.format("Reminder: Your interview for '%s' starts in %d minutes (%s).",
                    jobTitle, reminder.getReminderMinutesBefore(), startFormatted);
            if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
                message += " Join: " + interview.getMeetingLink();
            } else if (interview.getLocation() != null && !interview.getLocation().isBlank()) {
                message += " Location: " + interview.getLocation();
            }
            notifType = NotificationType.INTERVIEW_REMINDER;
            resourceType = RelatedResourceType.INTERVIEW;
            resourceId = interview.getId();
        } else {
            title = "Calendar Reminder";
            message = String.format("You have a scheduled calendar item starting in %d minutes.", reminder.getReminderMinutesBefore());
            notifType = NotificationType.GENERAL;
            resourceType = RelatedResourceType.GENERAL;
            resourceId = null;
        }

        String idempotencyKey = String.format("rem-exec-%d-att-%d", reminder.getId(), reminder.getRetryCount());
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(reminder.getUser().getId())
                .type(notifType)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(resourceId)
                .idempotencyKey(idempotencyKey)
                .build();

        notificationService.createNotification(command);

        if (domainEventPublisher != null) {
            try {
                Long companyId = (reminder.getEvent() != null && reminder.getEvent().getCalendar() != null && reminder.getEvent().getCalendar().getCompany() != null)
                        ? reminder.getEvent().getCalendar().getCompany().getId() : null;
                domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                        .eventType(com.hyrrapp.modules.automation.enums.EventType.CALENDAR_REMINDER_DUE)
                        .aggregateType("CalendarReminder")
                        .aggregateId(reminder.getId())
                        .userId(reminder.getUser() != null ? reminder.getUser().getId() : null)
                        .payload(java.util.Map.of(
                                "reminderId", reminder.getId(),
                                "eventId", reminder.getEvent() != null ? reminder.getEvent().getId() : -1L,
                                "interviewId", reminder.getInterview() != null ? reminder.getInterview().getId() : -1L,
                                "reminderMinutesBefore", reminder.getReminderMinutesBefore(),
                                "companyId", companyId != null ? companyId : -1L
                        ))
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to publish CALENDAR_REMINDER_DUE domain event: {}", ex.getMessage());
            }
        }
    }

    private void handleDeliveryFailure(CalendarReminder reminder, String errorMsg) {
        int nextRetry = reminder.getRetryCount() + 1;
        reminder.setRetryCount(nextRetry);
        reminder.setErrorMessage(errorMsg != null && errorMsg.length() > 1900 ? errorMsg.substring(0, 1900) : errorMsg);

        if (nextRetry >= reminder.getMaxRetries()) {
            reminder.setStatus(CalendarReminderStatus.FAILED);
            reminder.setNextRetryAt(null);
            log.error("Calendar reminder ID {} permanently FAILED after {} attempts", reminder.getId(), nextRetry);
        } else {
            reminder.setStatus(CalendarReminderStatus.RETRY_PENDING);
            long delaySeconds = (long) Math.min(3600, Math.pow(2, nextRetry) * 30);
            reminder.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            log.warn("Calendar reminder ID {} scheduled for retry attempt {} at {}", reminder.getId(), nextRetry, reminder.getNextRetryAt());
        }
        calendarReminderRepository.save(reminder);
    }
}
