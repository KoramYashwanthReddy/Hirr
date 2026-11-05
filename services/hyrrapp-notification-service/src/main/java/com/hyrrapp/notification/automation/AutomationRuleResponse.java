package com.hyrrapp.notification.automation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRuleResponse {

    private Long id;
    private String ruleKey;
    private String ruleName;
    private String description;
    private Long tenantId;
    private RuleTriggerType triggerType;
    private String triggerEventType;
    private List<AutomationCondition> conditions;
    private List<AutomationAction> actions;
    private RuleExecutionMode executionMode;
    private String cronExpression;
    private Integer scheduleDelaySeconds;
    private Integer version;
    private RuleStatus status;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AutomationRuleResponse fromEntity(NotificationAutomationRule entity, ObjectMapper objectMapper) {
        if (entity == null) return null;

        List<AutomationCondition> conditions = Collections.emptyList();
        List<AutomationAction> actions = Collections.emptyList();

        if (objectMapper != null) {
            try {
                if (entity.getConditionsJson() != null && !entity.getConditionsJson().isBlank()) {
                    conditions = objectMapper.readValue(entity.getConditionsJson(), new TypeReference<List<AutomationCondition>>() {});
                }
                if (entity.getActionsJson() != null && !entity.getActionsJson().isBlank()) {
                    actions = objectMapper.readValue(entity.getActionsJson(), new TypeReference<List<AutomationAction>>() {});
                }
            } catch (Exception ignored) {}
        }

        return AutomationRuleResponse.builder()
                .id(entity.getId())
                .ruleKey(entity.getRuleKey())
                .ruleName(entity.getRuleName())
                .description(entity.getDescription())
                .tenantId(entity.getTenantId())
                .triggerType(entity.getTriggerType())
                .triggerEventType(entity.getTriggerEventType())
                .conditions(conditions)
                .actions(actions)
                .executionMode(entity.getExecutionMode())
                .cronExpression(entity.getCronExpression())
                .scheduleDelaySeconds(entity.getScheduleDelaySeconds())
                .version(entity.getVersion())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

