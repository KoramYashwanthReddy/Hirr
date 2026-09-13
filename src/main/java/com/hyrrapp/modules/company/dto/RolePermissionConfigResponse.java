package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolePermissionConfigResponse {
    private CompanyRole role;
    private String roleNameFormatted;
    private String badgeClass;
    private String accessScope;
    private Long assignedMembersCount;
    private String assignedMembersFormatted;
    private List<String> memberNames;
    private String status;
    private List<String> permissions;
}
