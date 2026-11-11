package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessRuleOutcome;
import com.hyrrapp.modules.referral.completeness.model.CompletenessRuleSeverity;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RuleValidationResultDto {
    private String ruleCode;
    private String ruleName;
    private CompletenessRuleSeverity severity;
    private CompletenessRuleOutcome outcome;
    private String fieldName;
    private String remediationGuidance;
    private String actualValue;
    private String expectedCondition;
    private LocalDateTime evaluatedAt;
}

