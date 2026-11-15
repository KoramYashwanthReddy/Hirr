package com.hyrrapp.common.accessibility.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAccessibilityIssueRequest {
    private String evaluationId;

    @NotBlank(message = "Rule ID is required")
    private String ruleId;

    @NotBlank(message = "WCAG criterion is required")
    private String wcagCriterion;

    @Builder.Default
    private String severity = "MAJOR";

    @NotBlank(message = "Component name is required")
    private String componentName;

    @NotBlank(message = "Page URL is required")
    private String pageUrl;

    private String domSelector;

    @NotBlank(message = "Issue description is required")
    private String issueDescription;

    private String remediationGuidance;
    private String reportedBy;
    private String assignedTo;
}

