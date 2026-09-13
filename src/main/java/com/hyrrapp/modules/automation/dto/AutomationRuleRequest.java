package com.hyrrapp.modules.automation.dto;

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
public class AutomationRuleRequest {

    @NotBlank(message = "Rule name is required")
    private String name;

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
}
