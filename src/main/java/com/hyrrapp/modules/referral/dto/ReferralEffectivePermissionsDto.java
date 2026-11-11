package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Resolved effective referral permissions for an authenticated user in a target company context (Module 05).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralEffectivePermissionsDto {

    private Long userId;
    private String userEmail;
    private String globalRole;
    private Long evaluatedCompanyId;
    private boolean companyMembershipActive;
    private String companyRole;
    private boolean platformAdmin;
    private List<String> effectivePermissions;
    private List<String> deniedPermissions;
    private LocalDateTime evaluatedAt;
}

