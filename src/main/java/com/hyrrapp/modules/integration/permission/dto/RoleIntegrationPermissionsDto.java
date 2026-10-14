package com.hyrrapp.modules.integration.permission.dto;

import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleIntegrationPermissionsDto {
    private String role;
    private String roleDisplayName;
    private boolean companyRole;
    private boolean platformRole;
    private boolean configurable;
    private Set<IntegrationPermission> permissions;
    private List<String> memberNames;
    private long memberCount;
}
