package com.hyrrapp.notification.automation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleEvaluationTestResponse {

    private String ruleKey;
    private Integer ruleVersion;
    private boolean conditionMatched;
    private String rationale;
    private List<AutomationAction> wouldExecuteActions;
}

