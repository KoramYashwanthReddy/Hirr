package com.hyrrapp.common.contract.domainrole;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/domain-role-integration")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class DomainRoleIntegrationController {
    private final DomainRoleIntegrationService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<DomainRoleIntegrationDtos.Policy>> policy() { return ResponseEntity.ok(ApiResponse.success("Domain role integration policy retrieved", service.policy())); }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<DomainRoleIntegrationDtos.Role>>> roles() { return ResponseEntity.ok(ApiResponse.success("Domain roles retrieved", service.roles())); }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<DomainRoleIntegrationDtos.Readiness>> readiness() { return ResponseEntity.ok(ApiResponse.success("Domain role readiness retrieved", service.readiness())); }
}
