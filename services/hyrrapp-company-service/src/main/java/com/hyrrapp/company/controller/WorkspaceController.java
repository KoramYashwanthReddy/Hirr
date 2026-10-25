package com.hyrrapp.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.company.dto.WorkspaceDtos.*;
import com.hyrrapp.company.security.CompanyPrincipal;
import com.hyrrapp.company.service.WorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/workspaces", "/api/workspaces"})
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    @PostMapping("/company/{companyId}")
    public ResponseEntity<ApiResponse<WorkspaceResponse>> createWorkspace(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateWorkspaceRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        WorkspaceResponse response = workspaceService.createWorkspace(companyId, request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Workspace created successfully", response));
    }

    @GetMapping("/company/{companyId}")
    public ResponseEntity<ApiResponse<List<WorkspaceResponse>>> listWorkspaces(
            @PathVariable Long companyId,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        List<WorkspaceResponse> responses = workspaceService.listWorkspaces(companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Workspaces retrieved successfully", responses));
    }

    @GetMapping("/{workspaceId}")
    public ResponseEntity<ApiResponse<WorkspaceResponse>> getWorkspace(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        WorkspaceResponse response = workspaceService.getWorkspace(workspaceId, userId);
        return ResponseEntity.ok(ApiResponse.success("Workspace retrieved successfully", response));
    }

    @PutMapping("/{workspaceId}")
    public ResponseEntity<ApiResponse<WorkspaceResponse>> updateWorkspace(
            @PathVariable Long workspaceId,
            @Valid @RequestBody UpdateWorkspaceRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        WorkspaceResponse response = workspaceService.updateWorkspace(workspaceId, request, userId);
        return ResponseEntity.ok(ApiResponse.success("Workspace updated successfully", response));
    }

    @PostMapping("/{workspaceId}/members")
    public ResponseEntity<ApiResponse<WorkspaceMemberResponse>> addWorkspaceMember(
            @PathVariable Long workspaceId,
            @Valid @RequestBody AddWorkspaceMemberRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        WorkspaceMemberResponse response = workspaceService.addWorkspaceMember(workspaceId, request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Workspace member added successfully", response));
    }

    @GetMapping("/{workspaceId}/members")
    public ResponseEntity<ApiResponse<List<WorkspaceMemberResponse>>> listWorkspaceMembers(
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        List<WorkspaceMemberResponse> responses = workspaceService.listWorkspaceMembers(workspaceId, userId);
        return ResponseEntity.ok(ApiResponse.success("Workspace members retrieved successfully", responses));
    }
}
