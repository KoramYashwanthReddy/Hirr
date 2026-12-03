package com.hyrrapp.common.contract.permission;

import com.hyrrapp.common.api.ApiResponse;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/support/permission-registry")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class PermissionRegistryController {
    private final PermissionRegistryService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<PermissionRegistryModels.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Permission registry policy retrieved", service.policy()));
    }

    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<PermissionRegistryModels.PermissionDefinition>>>
    definitions(@RequestParam(required = false) @Size(max = 80) String q) {
        return ResponseEntity.ok(ApiResponse.success("Permission definitions retrieved", service.search(q)));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<PermissionRegistryModels.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Permission registry readiness retrieved", service.readiness()));
    }
}
