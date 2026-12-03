package com.hyrrapp.common.contract.permissionconstraint;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support/permission-constraints")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class PermissionConstraintController {
    private final PermissionConstraintService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<PermissionConstraintModels.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Permission constraint policy retrieved", service.policy()));
    }

    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<PermissionConstraintModels.ConstraintInventory>> inventory() {
        return ResponseEntity.ok(ApiResponse.success("Permission constraint inventory retrieved", service.inventory()));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<PermissionConstraintModels.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Permission constraint readiness retrieved", service.readiness()));
    }
}
