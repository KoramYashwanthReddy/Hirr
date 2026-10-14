package com.hyrrapp.modules.integration.permission.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.permission.dto.RoleIntegrationPermissionsDto;
import com.hyrrapp.modules.integration.permission.dto.UpdateRoleIntegrationPermissionsRequest;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * REST controller for Module 12: Role-Based Integration Permissions.
 * Exposes endpoints for inspecting and configuring role-to-permission mappings.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/permissions")
@RequiredArgsConstructor
public class IntegrationPermissionController {

    private final IntegrationAuthorizationService authorizationService;

    /**
     * Lists all available canonical integration permissions in HirrApp.
     */
    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<IntegrationPermissionDefinitionDto>>> listPermissionDefinitions(
            @AuthenticationPrincipal UserPrincipal principal) {
        validatePrincipal(principal);

        List<IntegrationPermissionDefinitionDto> definitions = Arrays.stream(IntegrationPermission.values())
                .map(p -> IntegrationPermissionDefinitionDto.builder()
                        .name(p.name())
                        .description(p.getDescription())
                        .underlyingCapability(p.getUnderlyingCapability().name())
                        .platformRestricted(p.isPlatformRestricted())
                        .build())
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Permission definitions retrieved successfully", definitions));
    }

    /**
     * Retrieves integration permissions mapped to each role for the given company or default scope.
     */
    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<RoleIntegrationPermissionsDto>>> getCompanyRolePermissions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId) {
        validatePrincipal(principal);

        List<RoleIntegrationPermissionsDto> roles = authorizationService.getCompanyRolePermissions(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Role integration permissions retrieved successfully", roles));
    }

    /**
     * Updates configurable integration permissions for a specific company role.
     */
    @PutMapping("/roles")
    public ResponseEntity<ApiResponse<RoleIntegrationPermissionsDto>> updateCompanyRolePermissions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody UpdateRoleIntegrationPermissionsRequest request) {
        validatePrincipal(principal);

        RoleIntegrationPermissionsDto updated = authorizationService.updateCompanyRolePermissions(principal, companyId, request);
        return ResponseEntity.ok(ApiResponse.success("Role integration permissions updated successfully", updated));
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access integration permission configurations");
        }
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class IntegrationPermissionDefinitionDto {
        private String name;
        private String description;
        private String underlyingCapability;
        private boolean platformRestricted;
    }
}
