package com.hyrrapp.modules.support.automation.dto;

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
public class UpdateRuleRequest {

    private String name;
    private String description;
    private String businessPurpose;
    private Integer priority;
    private String conflictPolicy;
    private String executionMode;
    private Boolean requiresApproval;
    private ConditionNodeDto conditions;
    private List<AutomationActionDto> actions;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Integer maxExecutionsPerHour;
}

