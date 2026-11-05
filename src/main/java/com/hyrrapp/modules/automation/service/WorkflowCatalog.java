package com.hyrrapp.modules.automation.service;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import org.springframework.stereotype.Component;
import java.util.Set;
@Component
public class WorkflowCatalog {
    private final Set<EventType> supportedTriggers = Set.of(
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
            EventType.CALENDAR_SYNC_CONFLICT_DETECTED,
            EventType.EXECUTION_FAILED,
            EventType.SCHEDULED,
            EventType.HIRING_DECISION_RECORDED,
            EventType.JOB_OFFER_ACCEPTED,
            EventType.INTERVIEW_EVALUATION_SUBMITTED,
            EventType.OFFER_STATUS_CHANGED,
            EventType.GOVERNANCE_FINDING_CREATED,
            EventType.RECOMMENDATION_GENERATED
    );
    private final Set<ActionType> supportedActions = Set.of(
            ActionType.CREATE_NOTIFICATION,
            ActionType.SEND_EMAIL,
            ActionType.SCHEDULE_FOLLOW_UP_EVENT,
            ActionType.CREATE_FOLLOWUP_TASK,
            ActionType.TRIGGER_WEBHOOK,
            ActionType.SEND_CALENDAR_REMINDER,
            ActionType.UPDATE_APPLICATION_STATUS,
            ActionType.REQUEST_RECOMMENDATION,
            ActionType.RECORD_GOVERNANCE_TASK,
            ActionType.SCHEDULE_INTERVIEW_REMINDER
    );
    public boolean supports(EventType value) { return supportedTriggers.contains(value); }
    public boolean supports(ActionType value) { return supportedActions.contains(value); }
    public Set<EventType> triggers() { return supportedTriggers; }
    public Set<ActionType> actions() { return supportedActions; }
}
