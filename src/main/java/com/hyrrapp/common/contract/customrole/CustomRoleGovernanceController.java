package com.hyrrapp.common.contract.customrole;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/custom-role-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class CustomRoleGovernanceController {
    private final CustomRoleGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<CustomRoleGovernanceDtos.Policy>> policy() { return ResponseEntity.ok(ApiResponse.success("Custom role policy retrieved", service.policy())); }

    @GetMapping("/sources")
    public ResponseEntity<ApiResponse<List<CustomRoleGovernanceDtos.Source>>> sources() { return ResponseEntity.ok(ApiResponse.success("Custom role sources retrieved", service.sources())); }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<CustomRoleGovernanceDtos.Readiness>> readiness() { return ResponseEntity.ok(ApiResponse.success("Custom role readiness retrieved", service.readiness())); }
}
