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
public class AutomationRuleDto {

    private String ruleId;
    private String companyId;
    private String name;
    private String description;
    private String businessPurpose;
    private String triggerType;
    private int priority;
    private String conflictPolicy;
    private String executionMode;
    private String status;
    private int currentVersion;
    private boolean requiresApproval;
    private ConditionNodeDto conditions;
    private List<AutomationActionDto> actions;
    private Long createdById;
    private String createdByName;
    private Long updatedById;
    private String updatedByName;
    private Long publishedById;
    private String publishedByName;
    private LocalDateTime publishedAt;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private LocalDateTime lastSuccessfulExecutionAt;
    private LocalDateTime lastFailureAt;
    private String lastFailureSummary;
    private int maxExecutionsPerHour;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

