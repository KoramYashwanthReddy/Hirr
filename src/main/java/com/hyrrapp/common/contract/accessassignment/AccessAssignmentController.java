package com.hyrrapp.common.contract.accessassignment;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.*;

@RestController
@RequestMapping("/api/v1/access-assignments")
@RequiredArgsConstructor
public class AccessAssignmentController {
    private final AccessAssignmentService service;

    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<AssignmentResponse>> createRole(@Valid @RequestBody CreateRoleAssignmentRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Role assignment created", service.createRole(request, actor)));
    }

    @PostMapping("/permissions")
    public ResponseEntity<ApiResponse<PermissionGrantResponse>> createPermission(@Valid @RequestBody CreatePermissionGrantRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Permission grant created", service.createPermission(request, actor)));
    }

    @GetMapping("/principals/{principalId}")
    public ResponseEntity<ApiResponse<PrincipalAccessResponse>> inspect(@PathVariable long principalId, @RequestParam(required = false) Long tenantId, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Principal access assignments retrieved", service.inspect(principalId, tenantId, actor)));
    }

    @PostMapping("/roles/{assignmentId}/revoke")
    public ResponseEntity<ApiResponse<AssignmentResponse>> revokeRole(@PathVariable long assignmentId, @Valid @RequestBody RevokeRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Role assignment revoked", service.revokeRole(assignmentId, request, actor)));
    }

    @PostMapping("/roles/{assignmentId}/suspend")
    public ResponseEntity<ApiResponse<AssignmentResponse>> suspendRole(@PathVariable long assignmentId, @Valid @RequestBody SuspendRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Role assignment suspended", service.suspendRole(assignmentId, request, actor)));
    }

    @PostMapping("/permissions/{grantId}/suspend")
    public ResponseEntity<ApiResponse<PermissionGrantResponse>> suspendPermission(@PathVariable long grantId, @Valid @RequestBody SuspendRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Permission grant suspended", service.suspendPermission(grantId, request, actor)));
    }

    @PostMapping("/permissions/{grantId}/revoke")
    public ResponseEntity<ApiResponse<PermissionGrantResponse>> revokePermission(@PathVariable long grantId, @Valid @RequestBody RevokeRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Permission grant revoked", service.revokePermission(grantId, request, actor)));
    }
}
