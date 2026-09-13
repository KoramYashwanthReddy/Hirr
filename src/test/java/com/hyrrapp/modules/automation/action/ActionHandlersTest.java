package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActionHandlersTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private CalendarIntegrationService calendarIntegrationService;

    @Mock
    private InterviewRepository interviewRepository;

    @InjectMocks
    private NotificationActionHandler notificationActionHandler;

    @InjectMocks
    private EmailActionHandler emailActionHandler;

    @InjectMocks
    private CalendarActionHandler calendarActionHandler;

    @Test
    @DisplayName("NotificationActionHandler should invoke NotificationService correctly")
    void testNotificationActionHandler() {
        assertThat(notificationActionHandler.getActionType()).isEqualTo(ActionType.CREATE_NOTIFICATION);

        OutboxEvent event = OutboxEvent.builder()
                .eventId("event-1")
                .eventType(EventType.INTERVIEW_CREATED)
                .aggregateType("INTERVIEW")
                .aggregateId(10L)
                .userId(1L)
                .build();

        AutomationRule rule = AutomationRule.builder().id(1L).actionType(ActionType.CREATE_NOTIFICATION).build();
        AutomationExecution execution = AutomationExecution.builder().id(1L).build();

        notificationActionHandler.execute(event, rule, execution, Map.of("company", "Stripe", "jobTitle", "Engineer"));

        verify(notificationService).createNotification(any());
    }

    @Test
    @DisplayName("EmailActionHandler should invoke EmailCommunicationService correctly")
    void testEmailActionHandler() {
        assertThat(emailActionHandler.getActionType()).isEqualTo(ActionType.SEND_EMAIL);

        OutboxEvent event = OutboxEvent.builder()
                .eventId("event-2")
                .eventType(EventType.APPLICATION_STATUS_CHANGED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(20L)
                .userId(2L)
                .build();

        AutomationRule rule = AutomationRule.builder().id(2L).actionType(ActionType.SEND_EMAIL).build();
        AutomationExecution execution = AutomationExecution.builder().id(2L).build();

        emailActionHandler.execute(event, rule, execution, Map.of("userEmail", "alice@example.com", "userName", "Alice"));

        verify(emailCommunicationService).sendEmail(any());
    }

    @Test
    @DisplayName("CalendarActionHandler should invoke CalendarIntegrationService correctly")
    void testCalendarActionHandler() {
        assertThat(calendarActionHandler.getActionType()).isEqualTo(ActionType.SYNC_CALENDAR);

        OutboxEvent event = OutboxEvent.builder()
                .eventId("event-3")
                .eventType(EventType.INTERVIEW_CREATED)
                .aggregateType("INTERVIEW")
                .aggregateId(30L)
                .userId(3L)
                .build();

        Interview interview = Interview.builder().id(30L).build();
        when(interviewRepository.findById(30L)).thenReturn(Optional.of(interview));

        AutomationRule rule = AutomationRule.builder().id(3L).actionType(ActionType.SYNC_CALENDAR).build();
        AutomationExecution execution = AutomationExecution.builder().id(3L).build();

        calendarActionHandler.execute(event, rule, execution, Map.of("userEmail", "bob@example.com"));

        verify(calendarIntegrationService).syncInterview(eq(30L), eq("bob@example.com"));
    }
}
