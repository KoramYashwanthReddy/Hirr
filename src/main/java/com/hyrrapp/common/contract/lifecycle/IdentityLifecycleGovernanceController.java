package com.hyrrapp.common.contract.lifecycle;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/identity-lifecycle-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class IdentityLifecycleGovernanceController {
    private final IdentityLifecycleGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<IdentityLifecycleGovernanceDtos.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Identity lifecycle policy retrieved", service.policy()));
    }

    @GetMapping("/implementations")
    public ResponseEntity<ApiResponse<List<IdentityLifecycleGovernanceDtos.Implementation>>> implementations() {
        return ResponseEntity.ok(ApiResponse.success("Identity lifecycle implementations retrieved", service.implementations()));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<IdentityLifecycleGovernanceDtos.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Identity lifecycle readiness retrieved", service.readiness()));
    }
}
