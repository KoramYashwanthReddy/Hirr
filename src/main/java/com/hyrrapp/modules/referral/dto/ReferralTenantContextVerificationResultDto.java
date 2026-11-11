package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Result of server-side tenant context verification (Module 06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTenantContextVerificationResultDto {

    private boolean verified;
    private String decision;
    private int httpStatus;
    private String errorCode;
    private String ruleId;
    private Long userId;
    private String userEmail;
    private Long requestedCompanyId;
    private Long resolvedTenantId;
    private String resolvedTenantName;
    private String resolvedCompanyRole;
    private boolean platformAdminBypass;
    private boolean databaseSessionContextSet;
    private String rationale;
    private LocalDateTime evaluatedAt;
}

