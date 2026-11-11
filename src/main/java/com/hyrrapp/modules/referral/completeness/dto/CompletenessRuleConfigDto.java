package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessRuleSeverity;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompletenessRuleConfigDto {
    private String ruleCode;
    private String ruleName;
    @Builder.Default
    private CompletenessRuleSeverity severity = CompletenessRuleSeverity.BLOCKING;
    @Builder.Default
    private Boolean enabled = true;
    private String fieldName;
    private Integer minCount;
    private Integer threshold;
    private String remediationGuidance;
}

