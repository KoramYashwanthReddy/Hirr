package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AutomationRuleResponse {

    private Long id;
    private String ruleCode; // e.g. R-001
    private String name;
    private String description;
    private EventType eventType;
    private ActionType actionType;
    private boolean enabled;
    private int priority;
    private String conditions;
    private String actionConfig;

    private String module;
    private String ruleType;
    private String priorityStr;
    private String triggerEvent;
    private String triggerMode;
    private String scope;
    private Integer delayMinutes;
    private String conditionStrategy;
    private String recipients;
    private String emailTemplate;
    private String calendarIntegration;
    private String tags;
    private String appliesTo;
    private String createdBy;
    private String status; // Active, Paused, Failed
    private int executions;
    private String lastRun;
    private String successRate;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}
