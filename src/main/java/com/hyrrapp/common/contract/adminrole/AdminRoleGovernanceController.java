package com.hyrrapp.common.contract.adminrole;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/admin-role-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class AdminRoleGovernanceController {
    private final AdminRoleGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<AdminRoleGovernanceDtos.Policy>> policy() { return ResponseEntity.ok(ApiResponse.success("Administrative role policy retrieved", service.policy())); }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<AdminRoleGovernanceDtos.Role>>> roles() { return ResponseEntity.ok(ApiResponse.success("Administrative roles retrieved", service.roles())); }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<AdminRoleGovernanceDtos.Readiness>> readiness() { return ResponseEntity.ok(ApiResponse.success("Administrative role readiness retrieved", service.readiness())); }
}
