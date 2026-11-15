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
public class AccessibilityRemediationDto {
    private Long id;
    private String remediationId;
    private String issueId;
    private String remediationSummary;
    private String changesAppliedJson;
    private String verificationMethod;
    private String remediatedBy;
    private String verifiedBy;
    private Instant verifiedAt;
    private String remediationStatus;
    private Instant createdAt;
}

