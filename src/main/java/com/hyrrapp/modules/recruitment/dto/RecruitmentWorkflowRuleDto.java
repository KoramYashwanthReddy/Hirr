package com.hyrrapp.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentWorkflowRuleDto {

    private String ruleKey;
    private String name;
    private String triggerEvent;
    private String conditionSummary;
    private List<String> actions;
    private boolean active;
}

