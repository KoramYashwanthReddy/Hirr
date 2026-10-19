package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateCalendarAutomationRuleRequest {

    private String name;
    private String description;
    private EventType eventType;
    private ActionType actionType;
    private Boolean enabled;
    private Integer priority;
    private String conditions;
    private String actionConfig;
    private Integer delayMinutes;
    private String scope;
}
