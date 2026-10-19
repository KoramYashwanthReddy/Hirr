package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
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
public class CalendarAutomationRuleDto {

    private Long id;
    private String name;
    private String description;
    private EventType eventType;
    private ActionType actionType;
    private boolean enabled;
    private int priority;
    private String conditions;
    private String actionConfig;
    private String module;
    private String triggerEvent;
    private String scope;
    private Integer delayMinutes;
    private Integer workflowVersion;
    private String status;
    private int executions;
    private String lastRun;
    private String successRate;
    private Long companyId;
    private Long ownerUserId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}
