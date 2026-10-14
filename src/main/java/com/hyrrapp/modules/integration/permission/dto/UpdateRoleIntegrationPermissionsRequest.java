package com.hyrrapp.modules.integration.permission.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRoleIntegrationPermissionsRequest {
    @NotNull(message = "Target company role is required")
    private CompanyRole role;

    @NotNull(message = "Permissions set cannot be null")
    private Set<IntegrationPermission> permissions;

    private String reason;
}
