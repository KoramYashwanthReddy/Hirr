package com.hyrrapp.modules.automation.service;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import org.springframework.stereotype.Component;
import java.util.Set;
@Component
public class WorkflowCatalog {
    private final Set<EventType> supportedTriggers = Set.of(EventType.APPLICATION_CREATED, EventType.APPLICATION_STATUS_CHANGED, EventType.INTERVIEW_CREATED, EventType.INTERVIEW_RESCHEDULED, EventType.INTERVIEW_CANCELLED, EventType.INTERVIEW_COMPLETED, EventType.INTERVIEW_NO_SHOW);
    private final Set<ActionType> supportedActions = Set.of(ActionType.CREATE_NOTIFICATION, ActionType.SEND_EMAIL);
    public boolean supports(EventType value) { return supportedTriggers.contains(value); }
    public boolean supports(ActionType value) { return supportedActions.contains(value); }
    public Set<EventType> triggers() { return supportedTriggers; }
    public Set<ActionType> actions() { return supportedActions; }
}
