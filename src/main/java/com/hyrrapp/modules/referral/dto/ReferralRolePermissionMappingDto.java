package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Role-to-permission mapping specification for a platform Role or company-scoped CompanyRole (Module 05).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralRolePermissionMappingDto {

    private String roleName;
    private String roleType;
    private String displayName;
    private String scope;
    private String description;
    private List<String> grantedPermissions;
    private List<String> explicitlyDeniedCapabilities;
    private boolean requiresCompanyMembership;
    private boolean canAccessPlatformAdmin;
}

