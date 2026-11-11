package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Result of evaluating a multi-tenant isolation or cross-tenant boundary scenario (Module 06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTenantIsolationSimulationResultDto {

    private String scenarioType;
    private boolean blocked;
    private boolean allowed;
    private int httpStatus;
    private String errorCode;
    private String ruleId;
    private String enforcementLayer;
    private Long actorCompanyId;
    private Long targetCompanyId;
    private boolean informationDisclosurePrevented;
    private String rationale;
    private String remediationGuidance;
    private LocalDateTime evaluatedAt;
}

