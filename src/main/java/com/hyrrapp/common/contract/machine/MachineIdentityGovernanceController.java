package com.hyrrapp.common.contract.machine;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/machine-identity-governance")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class MachineIdentityGovernanceController {
    private final MachineIdentityGovernanceService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<MachineIdentityGovernanceDtos.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Machine identity policy retrieved", service.policy()));
    }

    @GetMapping("/implementations")
    public ResponseEntity<ApiResponse<List<MachineIdentityGovernanceDtos.Implementation>>> implementations() {
        return ResponseEntity.ok(ApiResponse.success("Machine identity implementations retrieved", service.implementations()));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<MachineIdentityGovernanceDtos.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Machine identity readiness retrieved", service.readiness()));
    }
}
