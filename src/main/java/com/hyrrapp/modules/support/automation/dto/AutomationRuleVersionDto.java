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
public class AutomationRuleVersionDto {

    private String versionId;
    private String ruleId;
    private int versionNumber;
    private String triggerType;
    private ConditionNodeDto conditions;
    private List<AutomationActionDto> actions;
    private String conflictPolicy;
    private Long publishedById;
    private String publishedByName;
    private LocalDateTime publishedAt;
    private String changelogSummary;
}

