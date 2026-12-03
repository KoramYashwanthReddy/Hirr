package com.hyrrapp.common.contract.permission.compatibility;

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
@RequestMapping("/api/v1/support/permission-compatibility")
@RequiredArgsConstructor
@PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
public class PermissionCompatibilityController {
    private final PermissionCompatibilityService service;

    @GetMapping("/policy")
    public ResponseEntity<ApiResponse<PermissionCompatibilityModels.Policy>> policy() {
        return ResponseEntity.ok(ApiResponse.success("Permission compatibility policy retrieved", service.policy()));
    }

    @GetMapping("/catalogs")
    public ResponseEntity<ApiResponse<List<PermissionCompatibilityModels.CatalogEntry>>> catalogs(
            @RequestParam(required = false) @Size(max = 80) String q) {
        return ResponseEntity.ok(ApiResponse.success("Permission catalog compatibility retrieved", service.search(q)));
    }

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<PermissionCompatibilityModels.Readiness>> readiness() {
        return ResponseEntity.ok(ApiResponse.success("Permission compatibility readiness retrieved", service.readiness()));
    }
}
