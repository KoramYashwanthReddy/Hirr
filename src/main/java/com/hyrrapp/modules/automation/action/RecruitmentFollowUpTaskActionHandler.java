package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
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
public class RecruitmentFollowUpTaskActionHandler implements AutomationActionHandler {

    private final NotificationService notificationService;
    private final InterviewRepository interviewRepository;

    @Override
    public ActionType getActionType() {
        return ActionType.CREATE_FOLLOWUP_TASK;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        if (event.getUserId() == null) {
            log.warn("RecruitmentFollowUpTaskActionHandler skipped: missing userId (EventId: {})", event.getEventId());
            return;
        }

        Long interviewId = "INTERVIEW".equalsIgnoreCase(event.getAggregateType())
                ? event.getAggregateId()
                : (payload.get("interviewId") != null ? Long.valueOf(payload.get("interviewId").toString()) : null);

        String title = "Interview Follow-Up Action Required";
        String message = "Please review candidate notes and submit structured scorecard feedback.";

        if (interviewId != null) {
            Interview interview = interviewRepository.findById(interviewId).orElse(null);
            if (interview != null) {
                String candidateName = interview.getApplication() != null && interview.getApplication().getUser() != null
                        ? interview.getApplication().getUser().getName()
                        : "Candidate";
                String round = interview.getRound() != null ? interview.getRound().name() : "Round";
                title = String.format("Submit Scorecard: %s (%s)", candidateName, round);
                message = String.format("Interview with %s has concluded. Please complete candidate feedback.", candidateName);

                interview.setNotes(interview.getNotes() != null
                        ? interview.getNotes() + " | Automated follow-up task generated."
                        : "Automated follow-up task generated.");
                interviewRepository.save(interview);
            }
        }

        notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(event.getUserId())
                .type(NotificationType.INTERVIEW_REMINDER)
                .title(title)
                .message(message)
                .relatedResourceType(interviewId != null ? RelatedResourceType.INTERVIEW : RelatedResourceType.CALENDAR_EVENT)
                .relatedResourceId(interviewId != null ? interviewId : event.getAggregateId())
                .build());

        log.info("RecruitmentFollowUpTaskActionHandler generated task for user {} on aggregate {}#{}",
                event.getUserId(), event.getAggregateType(), event.getAggregateId());
    }
}
