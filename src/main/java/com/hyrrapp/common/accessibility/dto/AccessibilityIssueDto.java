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
public class AccessibilityIssueDto {
    private Long id;
    private String issueId;
    private String evaluationId;
    private String ruleId;
    private String wcagCriterion;
    private String severity;
    private String componentName;
    private String pageUrl;
    private String domSelector;
    private String issueDescription;
    private String remediationGuidance;
    private String status;
    private String reportedBy;
    private String assignedTo;
    private Instant createdAt;
    private Instant updatedAt;
}

