package com.hyrrapp.notification.governance.fitness;

import lombok.Builder;

@Builder
public record ArchitectureViolation(
        String ruleId,
        String ruleName,
        FitnessRuleSeverity severity,
        String offendingTarget,
        String violationDetail,
        String remediation,
        boolean isWaived,
        String waiverId
) {}

