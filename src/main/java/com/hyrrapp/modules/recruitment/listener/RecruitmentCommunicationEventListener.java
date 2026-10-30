package com.hyrrapp.modules.recruitment.listener;

import com.hyrrapp.modules.interview.event.InterviewCancelledEvent;
import com.hyrrapp.modules.interview.event.InterviewRescheduledEvent;
import com.hyrrapp.modules.interview.event.InterviewScheduledEvent;
import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitmentCommunicationEventListener {

    private final RecruitmentCommunicationService communicationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewScheduled(InterviewScheduledEvent event) {
        log.info("RecruitmentCommunicationEventListener: Processing interview scheduled event for interview ID {}", event.getInterviewId());
        try {
            communicationService.handleInterviewEvent(event.getInterviewId(), CommunicationCategory.INTERVIEW_INVITATION, null);
        } catch (Exception ex) {
            log.warn("Non-fatal communication dispatch error for scheduled interview ID {}: {}", event.getInterviewId(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewRescheduled(InterviewRescheduledEvent event) {
        log.info("RecruitmentCommunicationEventListener: Processing interview rescheduled event for interview ID {}", event.getInterviewId());
        try {
            communicationService.handleInterviewEvent(event.getInterviewId(), CommunicationCategory.INTERVIEW_SCHEDULE_CHANGE, null);
        } catch (Exception ex) {
            log.warn("Non-fatal communication dispatch error for rescheduled interview ID {}: {}", event.getInterviewId(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewCancelled(InterviewCancelledEvent event) {
        log.info("RecruitmentCommunicationEventListener: Processing interview cancelled event for interview ID {}", event.getInterviewId());
        try {
            communicationService.handleInterviewEvent(event.getInterviewId(), CommunicationCategory.INTERVIEW_CANCELLATION, null);
        } catch (Exception ex) {
            log.warn("Non-fatal communication dispatch error for cancelled interview ID {}: {}", event.getInterviewId(), ex.getMessage());
        }
    }
}

