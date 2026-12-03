package com.hyrrapp.common.contract.rolepermission;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/role-permission-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class RolePermissionGovernanceController {
    private final RolePermissionGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<RolePermissionGovernanceModels.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Role-permission governance policy retrieved", service.policy()));
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<RolePermissionGovernanceModels.RolePermissionOverview>> overview() {
        return ResponseEntity.ok(ApiResponse.success("Role-permission governance overview retrieved", service.overview()));
    }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<RolePermissionGovernanceModels.RoleConfiguration>>> roles() {
        return ResponseEntity.ok(ApiResponse.success("Role configurations retrieved", service.roleConfigurations()));
    }

    @GetMapping("/bundles")
    public ResponseEntity<ApiResponse<List<RolePermissionGovernanceModels.BundleOrTemplate>>> bundles() {
        return ResponseEntity.ok(ApiResponse.success("Permission bundles retrieved", service.bundles()));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<RolePermissionGovernanceModels.BundleOrTemplate>>> templates() {
        return ResponseEntity.ok(ApiResponse.success("Permission templates retrieved", service.templates()));
    }
}
