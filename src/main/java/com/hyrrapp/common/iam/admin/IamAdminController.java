package com.hyrrapp.common.iam.admin;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.hyrrapp.common.iam.admin.IamAdminModels.*;

@RestController
@RequestMapping("/api/v1/iam/admin")
@RequiredArgsConstructor
public class IamAdminController {

    private final IamAdminDashboardService dashboardService;
    private final IamAdminRoleService roleService;
    private final IamAdminSecurityService securityService;

    @GetMapping("/capabilities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleCapabilitySummary>> capabilities(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "IAM admin capabilities retrieved",
                securityService.capabilities(actor)
        ));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<IamAdminDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "IAM administration dashboard retrieved",
                dashboardService.getDashboard(tenantId, actor)
        ));
    }

    @GetMapping("/roles")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<SystemRoleSummary>>> listRoles(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String scopeType,
            @RequestParam(required = false) String classification,
            @RequestParam(required = false) String lifecycle,
            @RequestParam(required = false) Boolean protectedOnly,
            @RequestParam(defaultValue = "canonicalId") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "System roles retrieved",
                roleService.listRoles(tenantId, search, scopeType, classification, lifecycle, protectedOnly, sortBy, sortDir, page, size, actor)
        ));
    }

    @GetMapping("/roles/{roleId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SystemRoleDetailResponse>> getRoleDetail(
            @PathVariable long roleId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "System role detail retrieved",
                roleService.getRoleDetail(roleId, tenantId, actor)
        ));
    }

    @GetMapping("/roles/{roleId}/impact")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleImpactAssessment>> previewImpact(
            @PathVariable long roleId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "UPDATE") String operation,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role change impact assessment retrieved",
                roleService.previewImpact(roleId, tenantId, operation, actor)
        ));
    }

    @GetMapping("/roles/{roleId}/versions/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleVersionComparison>> compareVersions(
            @PathVariable long roleId,
            @RequestParam long baseRevision,
            @RequestParam long targetRevision,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role version comparison retrieved",
                roleService.compareVersions(roleId, baseRevision, targetRevision, tenantId, actor)
        ));
    }

    @GetMapping("/roles/{roleId}/identities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<AssignedIdentitySummary>>> listAssignedIdentities(
            @PathVariable long roleId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Assigned identities retrieved",
                roleService.listAssignedIdentities(roleId, tenantId, page, size, actor)
        ));
    }

    @GetMapping("/role-requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<RoleChangeRequestResponse>>> listChangeRequests(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) RoleChangeRequestStatus status,
            @RequestParam(required = false) Long targetRoleId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role governance requests retrieved",
                roleService.listChangeRequests(tenantId, status, targetRoleId, page, size, actor)
        ));
    }

    @PostMapping("/role-requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RoleChangeRequestResponse>> submitCreateRequest(
            @Valid @RequestBody CreateRoleChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role creation governance request submitted",
                roleService.submitCreateRequest(request, actor)
        ));
    }

    @PostMapping("/roles/{roleId}/clone-requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RoleChangeRequestResponse>> submitCloneRequest(
            @PathVariable long roleId,
            @Valid @RequestBody CloneRoleChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role clone governance request submitted",
                roleService.submitCloneRequest(roleId, request, actor)
        ));
    }

    @PostMapping("/roles/{roleId}/metadata-requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RoleChangeRequestResponse>> submitMetadataUpdateRequest(
            @PathVariable long roleId,
            @Valid @RequestBody UpdateRoleMetadataChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role metadata update request submitted",
                roleService.submitMetadataUpdateRequest(roleId, request, actor)
        ));
    }

    @PostMapping("/roles/{roleId}/lifecycle-requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RoleChangeRequestResponse>> submitLifecycleRequest(
            @PathVariable long roleId,
            @Valid @RequestBody LifecycleRoleChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role lifecycle transition request submitted",
                roleService.submitLifecycleRequest(roleId, request, actor)
        ));
    }

    @PostMapping("/role-requests/{requestId}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RoleChangeRequestResponse>> decideRequest(
            @PathVariable long requestId,
            @Valid @RequestBody DecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role governance request decision recorded",
                roleService.decideRequest(requestId, request, actor)
        ));
    }

    @PostMapping("/role-requests/{requestId}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RoleChangeRequestResponse>> publishRequest(
            @PathVariable long requestId,
            @Valid @RequestBody PublishRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role governance request publish attempt processed",
                roleService.publishRequest(requestId, request, actor)
        ));
    }

    @GetMapping("/activity")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<ActivityItem>>> listActivity(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String targetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "IAM administrative activity history retrieved",
                roleService.listActivityHistory(tenantId, targetId, page, size, actor)
        ));
    }
}
