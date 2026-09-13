package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class EmailActionHandler implements AutomationActionHandler {

    private final EmailCommunicationService emailCommunicationService;

    @Override
    public ActionType getActionType() {
        return ActionType.SEND_EMAIL;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        if (event.getUserId() == null) {
            log.warn("EmailActionHandler skipped: event has no userId (EventId: {})", event.getEventId());
            return;
        }

        EmailType emailType = switch (event.getEventType()) {
            case APPLICATION_CREATED -> EmailType.APPLICATION_CREATED;
            case APPLICATION_STATUS_CHANGED -> EmailType.APPLICATION_STATUS_CHANGED;
            case INTERVIEW_CREATED -> EmailType.INTERVIEW_CREATED;
            case INTERVIEW_RESCHEDULED -> EmailType.INTERVIEW_RESCHEDULED;
            case INTERVIEW_CANCELLED -> EmailType.INTERVIEW_CANCELLED;
            case INTERVIEW_COMPLETED -> EmailType.INTERVIEW_COMPLETED;
            case INTERVIEW_NO_SHOW -> EmailType.INTERVIEW_NO_SHOW;
            case INTERVIEW_REMINDER_DUE -> EmailType.INTERVIEW_REMINDER;
            case USER_REGISTERED -> EmailType.WELCOME;
            case PASSWORD_RESET_REQUESTED -> EmailType.PASSWORD_RESET;
            default -> EmailType.GENERAL;
        };

        String recipientEmail = (String) payload.get("userEmail");
        String recipientName = (String) payload.get("userName");

        SendEmailRequest request = SendEmailRequest.builder()
                .userId(event.getUserId())
                .recipientEmail(recipientEmail)
                .recipientName(recipientName)
                .emailType(emailType)
                .templateVariables(payload)
                .relatedResourceType(event.getAggregateType())
                .relatedResourceId(event.getAggregateId())
                .idempotencyKey(String.format("auto-email-%s-%d", event.getEventId(), rule.getId()))
                .build();

        emailCommunicationService.sendEmail(request);
        log.info("EmailActionHandler dispatched email for eventId: {}, emailType: {}", event.getEventId(), emailType);
    }
}
