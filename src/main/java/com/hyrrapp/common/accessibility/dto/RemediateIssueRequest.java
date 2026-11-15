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
public class RemediateIssueRequest {
    @NotBlank(message = "Remediation summary is required")
    private String remediationSummary;

    private String changesAppliedJson;

    @Builder.Default
    private String verificationMethod = "AUTOMATED_RETEST";

    private String remediatedBy;
}

