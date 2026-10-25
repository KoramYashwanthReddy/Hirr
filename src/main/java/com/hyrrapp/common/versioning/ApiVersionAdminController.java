package com.hyrrapp.common.versioning;

import com.hyrrapp.common.api.ApiResponse;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Super Admin & Platform Governance API for managing API lifecycle states,
 * deprecation registries, and invocation metrics (Module 52).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/api-governance", "/api/super-admin/api-governance"})
@RequiredArgsConstructor
public class ApiVersionAdminController {

    private final ApiDeprecationRegistry registry;

    @GetMapping("/endpoints")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<ApiEndpointMetadata>>> getAllEndpoints() {
        List<ApiEndpointMetadata> list = registry.getAllEndpoints();
        return ResponseEntity.ok(ApiResponse.success("API endpoints retrieved successfully", list));
    }

    @GetMapping("/deprecated")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<ApiEndpointMetadata>>> getDeprecatedEndpoints() {
        List<ApiEndpointMetadata> list = registry.getDeprecatedEndpoints();
        return ResponseEntity.ok(ApiResponse.success("Deprecated API endpoints retrieved successfully", list));
    }

    @PostMapping("/endpoints/state")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Boolean>> updateEndpointState(@RequestBody UpdateApiStateRequest request) {
        boolean updated = registry.updateState(request.getMethod(), request.getPath(), request.getNewState());
        if (updated) {
            log.info("API Governance state updated for {} {}: {}", request.getMethod(), request.getPath(), request.getNewState());
            return ResponseEntity.ok(ApiResponse.success("Endpoint state updated successfully", true));
        } else {
            return ResponseEntity.status(404).body(ApiResponse.error("Endpoint pattern not found in registry"));
        }
    }

    @Data
    public static class UpdateApiStateRequest {
        private String method;
        private String path;
        private ApiLifecycleState newState;
    }
}
