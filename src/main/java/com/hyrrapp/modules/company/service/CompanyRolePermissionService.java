package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.RolePermissionConfigResponse;
import com.hyrrapp.modules.company.dto.UpdateRolePermissionsRequest;
import com.hyrrapp.modules.company.entity.CompanyRole;

import java.util.List;

public interface CompanyRolePermissionService {

    List<RolePermissionConfigResponse> getCompanyRoleConfigs(Long companyId, User currentUser);

    RolePermissionConfigResponse getRoleConfig(Long companyId, CompanyRole role, User currentUser);

    RolePermissionConfigResponse updateRoleConfig(Long companyId, CompanyRole role, UpdateRolePermissionsRequest request, User currentUser);
}
