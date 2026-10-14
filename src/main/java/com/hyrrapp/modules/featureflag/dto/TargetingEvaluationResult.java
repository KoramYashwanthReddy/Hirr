package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TargetingEvaluationResult {

    private boolean eligible;
    private EvaluationOutcome outcome;
    private String reason;
    private Long matchedRuleId;
    private String matchedRuleName;
}
