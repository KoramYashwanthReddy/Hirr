package com.hyrrapp.common.contract.permissionlifecycle;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/permission-lifecycle")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class PermissionLifecycleController {
    private final PermissionLifecycleService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<PermissionLifecycleModels.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Permission lifecycle policy retrieved", service.policy()));
    }

    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<List<PermissionLifecycleModels.PermissionLifecycle>>> inventory() {
        return ResponseEntity.ok(ApiResponse.success("Permission lifecycle inventory retrieved", service.inventory()));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<PermissionLifecycleModels.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Permission lifecycle readiness retrieved", service.readiness()));
    }
}
