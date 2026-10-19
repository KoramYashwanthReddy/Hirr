package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateCalendarAutomationRuleRequest {

    @NotBlank(message = "Rule name is required")
    private String name;

    private String description;

    @NotNull(message = "eventType is required")
    private EventType eventType;

    @NotNull(message = "actionType is required")
    private ActionType actionType;

    @Builder.Default
    private Boolean enabled = true;

    @Builder.Default
    private Integer priority = 10;

    private String conditions;

    private String actionConfig;

    @Builder.Default
    private Integer delayMinutes = 0;

    private String scope; // COMPANY or PERSONAL

    private Long companyId;
}
