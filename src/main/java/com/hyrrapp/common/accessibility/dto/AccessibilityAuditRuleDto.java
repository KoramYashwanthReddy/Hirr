package com.hyrrapp.common.accessibility.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessibilityAuditRuleDto {
    private Long id;
    private String ruleId;
    private String wcagCriterion;
    private String wcagLevel;
    private String wcagPrinciple;
    private String title;
    private String description;
    private String evaluationType;
    private String targetElementSelector;
    private String severity;
    private Boolean isActive;
    private Instant createdAt;
}

