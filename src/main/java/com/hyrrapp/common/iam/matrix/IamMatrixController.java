package com.hyrrapp.common.iam.matrix;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.hyrrapp.common.iam.matrix.IamMatrixModels.*;

@RestController
@RequestMapping("/api/v1/iam/matrix")
@RequiredArgsConstructor
public class IamMatrixController {

    private final IamPermissionCatalogService catalogService;
    private final IamRoleHierarchyExplorerService hierarchyService;
    private final IamRolePermissionMatrixService matrixService;

    @GetMapping("/catalog/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CatalogSummary>> catalogSummary(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Permission catalog summary retrieved",
                catalogService.getCatalogSummary(tenantId, actor)
        ));
    }

    @GetMapping("/catalog/permissions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<PermissionCatalogItem>>> listPermissions(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String namespace,
            @RequestParam(required = false) String resource,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String sensitivity,
            @RequestParam(required = false) String lifecycleStatus,
            @RequestParam(required = false) Boolean protectedOnly,
            @RequestParam(required = false) Boolean nonDelegableOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Permission catalog retrieved",
                catalogService.listPermissions(
                        tenantId, search, domain, namespace, resource, action,
                        sensitivity, lifecycleStatus, protectedOnly, nonDelegableOnly, page, size, actor
                )
        ));
    }

    @GetMapping("/catalog/permissions/{permissionKey}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PermissionCatalogDetail>> permissionDetail(
            @PathVariable String permissionKey,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Permission detail retrieved",
                catalogService.getPermissionDetail(permissionKey, tenantId, actor)
        ));
    }

    @GetMapping("/catalog/bundles")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PermissionBundleSummary>>> listBundles(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Permission bundles retrieved",
                catalogService.listBundles(tenantId, actor)
        ));
    }

    @PostMapping("/catalog/metadata-requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<MatrixChangeRequestResponse>> submitPermissionMetadataRequest(
            @Valid @RequestBody PermissionMetadataChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Permission metadata change request submitted",
                catalogService.submitMetadataChangeRequest(request, actor)
        ));
    }

    @GetMapping("/hierarchy/graph")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleHierarchyGraphResponse>> hierarchyGraph(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String rootRole,
            @RequestParam(defaultValue = "4") int maxDepth,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role hierarchy graph retrieved",
                hierarchyService.getHierarchyGraph(tenantId, rootRole, maxDepth, actor)
        ));
    }

    @GetMapping("/hierarchy/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleHierarchyComparison>> compareHierarchies(
            @RequestParam String leftRole,
            @RequestParam String rightRole,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role hierarchy comparison retrieved",
                hierarchyService.compareHierarchies(leftRole, rightRole, tenantId, actor)
        ));
    }

    @PostMapping("/hierarchy/requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<MatrixChangeRequestResponse>> submitHierarchyRequest(
            @Valid @RequestBody HierarchyChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role hierarchy change request submitted",
                hierarchyService.submitHierarchyChangeRequest(request, actor)
        ));
    }

    @GetMapping("/grid")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RolePermissionMatrixResponse>> getMatrix(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) List<String> roles,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role-permission matrix retrieved",
                matrixService.getMatrix(tenantId, domain, search, roles, page, size, actor)
        ));
    }

    @GetMapping("/compare-roles")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleToRoleComparison>> compareRoles(
            @RequestParam String leftRole,
            @RequestParam String rightRole,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Role-to-role permission comparison retrieved",
                matrixService.compareRoles(leftRole, rightRole, tenantId, actor)
        ));
    }

    @PostMapping("/impact-preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<MappingImpactPreview>> previewImpact(
            @Valid @RequestBody BulkMappingChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Mapping change impact preview computed",
                matrixService.previewBulkMappingImpact(request, actor)
        ));
    }

    @GetMapping("/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<MatrixChangeRequestResponse>>> listRequests(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) ChangeRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Matrix change requests retrieved",
                matrixService.listChangeRequests(tenantId, status, page, size, actor)
        ));
    }

    @PostMapping("/requests/bulk")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<MatrixChangeRequestResponse>> submitBulkMappingRequest(
            @Valid @RequestBody BulkMappingChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Bulk role-permission mapping request submitted",
                matrixService.submitBulkMappingRequest(request, actor)
        ));
    }

    @PostMapping("/requests/{requestId}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<MatrixChangeRequestResponse>> decideRequest(
            @PathVariable long requestId,
            @Valid @RequestBody MatrixDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Matrix change request decision recorded",
                matrixService.decideChangeRequest(requestId, request, actor)
        ));
    }

    @PostMapping("/requests/{requestId}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<MatrixChangeRequestResponse>> publishRequest(
            @PathVariable long requestId,
            @Valid @RequestBody MatrixPublishRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Matrix change request publish processed",
                matrixService.publishChangeRequest(requestId, request, actor)
        ));
    }

    @GetMapping("/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> exportCsv(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) List<String> roles,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String csv = matrixService.exportMatrixCsv(tenantId, domain, roles, actor);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=role-permission-matrix.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
