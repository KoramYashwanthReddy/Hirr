package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Aggregated overview of the Referral Role-Based Access Control & Permission Matrix (Module 05).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPermissionMatrixOverviewDto {

    private String status;
    private int totalPermissions;
    private int totalPlatformRoles;
    private int totalCompanyRoles;
    private int totalMappedRoles;
    private int platformRestrictedPermissionsCount;
    private int companyScopedPermissionsCount;
    private int personalOwnershipPermissionsCount;
    private boolean financialDisbursementLocked;
    private List<String> authorizationPrinciples;
    private LocalDateTime evaluatedAt;
}

