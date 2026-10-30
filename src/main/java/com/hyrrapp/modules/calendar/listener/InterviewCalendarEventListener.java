package com.hyrrapp.modules.calendar.listener;

import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.interview.event.InterviewCancelledEvent;
import com.hyrrapp.modules.interview.event.InterviewRescheduledEvent;
import com.hyrrapp.modules.interview.event.InterviewScheduledEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class InterviewCalendarEventListener {

    private final CalendarIntegrationService calendarIntegrationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewScheduled(InterviewScheduledEvent event) {
        log.info("InterviewCalendarEventListener: Synchronizing newly scheduled interview ID {}", event.getInterviewId());
        try {
            calendarIntegrationService.syncInterview(event.getInterviewId(), event.getActorEmail());
        } catch (Exception ex) {
            log.warn("Non-fatal background calendar sync failure for scheduled interview ID {}: {}",
                    event.getInterviewId(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewRescheduled(InterviewRescheduledEvent event) {
        log.info("InterviewCalendarEventListener: Synchronizing rescheduled interview ID {}", event.getInterviewId());
        try {
            calendarIntegrationService.updateInterviewEvent(event.getInterviewId());
        } catch (Exception ex) {
            log.warn("Non-fatal background calendar sync failure for rescheduled interview ID {}: {}",
                    event.getInterviewId(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewCancelled(InterviewCancelledEvent event) {
        log.info("InterviewCalendarEventListener: Synchronizing cancelled interview ID {}", event.getInterviewId());
        try {
            calendarIntegrationService.cancelInterviewEvent(event.getInterviewId());
        } catch (Exception ex) {
            log.warn("Non-fatal background calendar sync failure for cancelled interview ID {}: {}",
                    event.getInterviewId(), ex.getMessage());
        }
    }
}

