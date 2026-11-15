package com.hyrrapp.modules.support.automation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRuleRequest {

    private String companyId; // Defaults to 'ALL' if null/blank

    @NotBlank(message = "Rule name is required")
    private String name;

    private String description;
    private String businessPurpose;

    @NotBlank(message = "Trigger type is required")
    private String triggerType;

    @Builder.Default
    private int priority = 50;

    @Builder.Default
    private String conflictPolicy = "STOP_AFTER_FIRST_MATCH";

    @Builder.Default
    private String executionMode = "AUTOMATIC";

    @Builder.Default
    private boolean requiresApproval = false;

    private ConditionNodeDto conditions;

    @NotNull(message = "Actions list cannot be null")
    private List<AutomationActionDto> actions;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;

    @Builder.Default
    private int maxExecutionsPerHour = 100;
}

