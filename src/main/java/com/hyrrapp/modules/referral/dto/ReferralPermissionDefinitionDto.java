package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metadata and role-mapping specification for a single ReferralPermission (Module 05).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPermissionDefinitionDto {

    private String permission;
    private String category;
    private String categoryDisplayName;
    private String scope;
    private String scopeDisplayName;
    private String description;
    private boolean ownershipRequired;
    private boolean companyContextRequired;
    private boolean highRisk;
    private boolean deniedByDefault;
    private List<String> allowedPlatformRoles;
    private List<String> allowedCompanyRoles;
}

