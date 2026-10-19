package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class CalendarReminderActionHandler implements AutomationActionHandler {

    private final CalendarEventRepository calendarEventRepository;
    private final NotificationService notificationService;
    private final EmailCommunicationService emailCommunicationService;

    @Override
    public ActionType getActionType() {
        return ActionType.SEND_CALENDAR_REMINDER;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        Long eventId = "CALENDAR_EVENT".equalsIgnoreCase(event.getAggregateType())
                ? event.getAggregateId()
                : (payload.get("eventId") != null ? Long.valueOf(payload.get("eventId").toString()) : null);

        if (eventId == null) {
            log.warn("CalendarReminderActionHandler skipped: missing eventId (OutboxEvent: {})", event.getEventId());
            return;
        }

        CalendarEvent calendarEvent = calendarEventRepository.findById(eventId).orElse(null);
        if (calendarEvent == null) {
            log.warn("CalendarReminderActionHandler: CalendarEvent ID {} not found", eventId);
            return;
        }

        String eventTitle = calendarEvent.getTitle() != null ? calendarEvent.getTitle() : "Upcoming Event";
        String timeStr = calendarEvent.getStartTime() != null ? calendarEvent.getStartTime().toString() : "soon";

        // Notify creator/owner
        if (event.getUserId() != null) {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(event.getUserId())
                    .type(NotificationType.CALENDAR_EVENT_REMINDER)
                    .title("Event Reminder: " + eventTitle)
                    .message(String.format("Reminder: '%s' is scheduled at %s.", eventTitle, timeStr))
                    .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                    .relatedResourceId(calendarEvent.getId())
                    .build());
        }

        // Notify participants
        if (calendarEvent.getParticipants() != null) {
            for (CalendarParticipant participant : calendarEvent.getParticipants()) {
                if (participant.getUser() != null) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(participant.getUser().getId())
                            .type(NotificationType.CALENDAR_EVENT_REMINDER)
                            .title("Event Reminder: " + eventTitle)
                            .message(String.format("Reminder: '%s' starts at %s. Location/Link: %s",
                                    eventTitle, timeStr,
                                    calendarEvent.getMeetingLink() != null ? calendarEvent.getMeetingLink() : (calendarEvent.getLocation() != null ? calendarEvent.getLocation() : "TBD")))
                            .relatedResourceType(RelatedResourceType.CALENDAR_EVENT)
                            .relatedResourceId(calendarEvent.getId())
                            .build());
                }

                if (participant.getEmail() != null && !participant.getEmail().isBlank()) {
                    try {
                        emailCommunicationService.sendEmail(SendEmailRequest.builder()
                                .userId(participant.getUser() != null ? participant.getUser().getId() : event.getUserId())
                                .recipientEmail(participant.getEmail())
                                .recipientName(participant.getName() != null ? participant.getName() : participant.getEmail())
                                .emailType(EmailType.CALENDAR_EVENT_REMINDER)
                                .templateVariables(payload)
                                .relatedResourceType("CALENDAR_EVENT")
                                .relatedResourceId(calendarEvent.getId())
                                .idempotencyKey(String.format("remind-%s-%d-%s", event.getEventId(), rule.getId(), participant.getEmail()))
                                .build());
                    } catch (Exception ex) {
                        log.warn("Failed to dispatch participant reminder email to {}: {}", participant.getEmail(), ex.getMessage());
                    }
                }
            }
        }

        log.info("CalendarReminderActionHandler sent reminders for event ID: {} (Rule: {})", eventId, rule.getName());
    }
}
