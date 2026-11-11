package com.hyrrapp.modules.referral.fraud.risk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Result of evaluating a single deterministic fraud risk rule against a referral submission (Module 100).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskRuleEvaluationResult {
    private String ruleId;
    private String ruleName;
    private boolean triggered;
    private int score;
    private String reason;
    private Map<String, Object> metadata;
}

