package com.hyrrapp.modules.support.requirements.dto;

import com.hyrrapp.modules.support.requirements.entity.PermissionState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRolePermissionDto {
    private Long id;
    private String roleName;
    private String roleType;
    private String capability;
    private String domain;
    private PermissionState permissionState;
    private String resourceScope;
    private String ownershipConditions;
    private String additionalApprovals;
    private String prohibitedActions;
    private String auditRequirements;
}

