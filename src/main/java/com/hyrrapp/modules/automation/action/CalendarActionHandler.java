package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class CalendarActionHandler implements AutomationActionHandler {

    private final CalendarIntegrationService calendarIntegrationService;
    private final InterviewRepository interviewRepository;

    @Override
    public ActionType getActionType() {
        return ActionType.SYNC_CALENDAR;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        if (!"INTERVIEW".equalsIgnoreCase(event.getAggregateType())) {
            log.warn("CalendarActionHandler skipped: non-interview aggregate (EventId: {})", event.getEventId());
            return;
        }

        Long interviewId = event.getAggregateId();
        String userEmail = (String) payload.get("userEmail");

        if (interviewId == null) {
            log.warn("CalendarActionHandler skipped: missing interviewId");
            return;
        }

        Interview interview = interviewRepository.findById(interviewId).orElse(null);
        if (interview == null) {
            log.warn("CalendarActionHandler: Interview ID {} no longer exists. Skipping action.", interviewId);
            return;
        }

        switch (event.getEventType()) {
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED -> {
                if (userEmail != null && !userEmail.isBlank()) {
                    try {
                        calendarIntegrationService.syncInterview(interviewId, userEmail);
                        log.info("CalendarActionHandler synced interview ID: {}", interviewId);
                    } catch (Exception ex) {
                        log.warn("CalendarActionHandler sync deferred/failed: {}", ex.getMessage());
                    }
                }
            }
            case INTERVIEW_CANCELLED -> {
                calendarIntegrationService.cancelInterviewEvent(interview);
                log.info("CalendarActionHandler cancelled calendar event for interview ID: {}", interviewId);
            }
            default -> log.info("CalendarActionHandler no-op for event type: {}", event.getEventType());
        }
    }
}
