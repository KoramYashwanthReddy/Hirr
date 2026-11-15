package com.hyrrapp.common.closure.dto;

import lombok.*;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseDecisionDto {
    private String decisionId;
    private String releaseVersion;
    private String outcome; // APPROVED_FOR_PRODUCTION_RELEASE, CONDITIONALLY_ACCEPTABLE, NOT_APPROVED, INSUFFICIENT_EVIDENCE
    private String rationale;
    private String releaseDigestSha256;
    private Boolean mandatoryGatesPassed;
    private String authorizedBy;
    private String authorizedRole;
    private Instant authorizedAt;
    private String status;
}

