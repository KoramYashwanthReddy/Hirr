package com.hyrrapp.notification.governance.fitness;

import lombok.Builder;

@Builder
public record ArchitectureFitnessRule(
        String ruleId,
        String name,
        FitnessRuleCategory category,
        FitnessRuleSeverity severity,
        String description,
        String remediationGuidance,
        String enforcementStage,
        boolean waiverPermitted
) {}

