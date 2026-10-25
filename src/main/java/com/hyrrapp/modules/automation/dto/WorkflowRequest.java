package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class WorkflowRequest {
    @NotBlank
    @Size(max = 150)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull
    private EventType eventType;

    @NotNull
    private ActionType actionType;

    @Size(max = 16_384)
    private String conditions;

    @Size(max = 16_384)
    private String actionConfig;

    private Integer priority = 10;

    private Long companyId;

    private Integer delayMinutes = 0;
}
