package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Result of a referral authorization evaluation and privilege-escalation boundary check (Module 05).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAccessEvaluationResultDto {

    private boolean allowed;
    private String decision;
    private int httpStatus;
    private String errorCode;
    private String permission;
    private String evaluatedScope;
    private String evaluatedRole;
    private Long evaluatedCompanyId;
    private boolean companyMembershipVerified;
    private boolean ownershipVerified;
    private String rationale;
    private LocalDateTime evaluatedAt;
}

