package com.hyrrapp.modules.jobs.authenticity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRiskRuleTriggerDto {
    private String ruleId;
    private String ruleName;
    private String severity;
    private int pointValue;
    private String reason;
    private String evidenceSnippet;
}
