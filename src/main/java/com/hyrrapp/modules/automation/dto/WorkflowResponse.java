package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.entity.AutomationRule;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class WorkflowResponse {
    Long id;
    String name;
    String description;
    String eventType;
    String actionType;
    String conditions;
    String actionConfig;
    String status;
    String lifecycleStatus;
    Integer version;
    Integer priority;
    Long companyId;
    Integer delayMinutes;
    String approvedBy;
    String approvedAt;
    String publishedAt;
    String approvalNotes;
    String createdAt;
    String updatedAt;

    public static WorkflowResponse from(AutomationRule r) {
        return builder()
                .id(r.getId())
                .name(r.getName())
                .description(r.getDescription())
                .eventType(r.getEventType() != null ? r.getEventType().name() : null)
                .actionType(r.getActionType() != null ? r.getActionType().name() : null)
                .conditions(r.getConditions())
                .actionConfig(r.getActionConfig())
                .status(r.getStatus())
                .lifecycleStatus(r.getLifecycleStatus() != null ? r.getLifecycleStatus().name() : null)
                .version(r.getWorkflowVersion())
                .priority(r.getPriority())
                .companyId(r.getCompanyId())
                .delayMinutes(r.getDelayMinutes())
                .approvedBy(r.getApprovedBy())
                .approvedAt(r.getApprovedAt() != null ? r.getApprovedAt().toString() : null)
                .publishedAt(r.getPublishedAt() != null ? r.getPublishedAt().toString() : null)
                .approvalNotes(r.getApprovalNotes())
                .createdAt(r.getCreatedAt() != null ? r.getCreatedAt().toString() : null)
                .updatedAt(r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : null)
                .build();
    }
}
