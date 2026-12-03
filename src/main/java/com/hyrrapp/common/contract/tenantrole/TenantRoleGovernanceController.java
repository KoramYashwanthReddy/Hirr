package com.hyrrapp.common.contract.tenantrole;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/tenant-role-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class TenantRoleGovernanceController {
    private final TenantRoleGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<TenantRoleGovernanceDtos.Policy>> policy() { return ResponseEntity.ok(ApiResponse.success("Tenant role policy retrieved", service.policy())); }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<TenantRoleGovernanceDtos.Role>>> roles() { return ResponseEntity.ok(ApiResponse.success("Tenant roles retrieved", service.roles())); }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<TenantRoleGovernanceDtos.Readiness>> readiness() { return ResponseEntity.ok(ApiResponse.success("Tenant role readiness retrieved", service.readiness())); }
}
