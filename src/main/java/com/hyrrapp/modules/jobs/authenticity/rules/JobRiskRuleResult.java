package com.hyrrapp.modules.jobs.authenticity.rules;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRiskRuleResult {
    private boolean triggered;
    private String ruleId;
    private String ruleName;
    private String severity;
    private int points;
    private boolean requiresReview;
    private String reason;
    private String evidenceSnippet;

    public static JobRiskRuleResult notTriggered(String ruleId, String ruleName) {
        return JobRiskRuleResult.builder()
                .triggered(false)
                .ruleId(ruleId)
                .ruleName(ruleName)
                .points(0)
                .requiresReview(false)
                .build();
    }
}
