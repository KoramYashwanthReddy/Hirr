package com.hyrrapp.modules.automation.dto;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import lombok.Builder;
import lombok.Value;
@Value @Builder
public class WorkflowResponse {
    Long id; String name; String description; String eventType; String actionType; String conditions; String actionConfig; String status; Integer version; Integer priority;
    public static WorkflowResponse from(AutomationRule r) { return builder().id(r.getId()).name(r.getName()).description(r.getDescription()).eventType(r.getEventType().name()).actionType(r.getActionType().name()).conditions(r.getConditions()).actionConfig(r.getActionConfig()).status(r.getStatus()).version(r.getWorkflowVersion()).priority(r.getPriority()).build(); }
}
