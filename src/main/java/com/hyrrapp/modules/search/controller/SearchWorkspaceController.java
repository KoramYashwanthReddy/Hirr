package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.workspace.dto.SearchWorkspaceDtos.*;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceResourceType;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceSortOrder;
import com.hyrrapp.modules.search.workspace.service.SearchWorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/workspace")
@RequiredArgsConstructor
public class SearchWorkspaceController {

    private final SearchWorkspaceService workspaceService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<WorkspaceOverviewDto>> getOverview(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceOverviewDto overview = workspaceService.getWorkspaceOverview(principal);
        return ResponseEntity.ok(ApiResponse.success("Workspace overview retrieved successfully", overview));
    }

    @GetMapping("/collections")
    public ResponseEntity<ApiResponse<List<WorkspaceCollectionDto>>> listCollections(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<WorkspaceCollectionDto> collections = workspaceService.listCollections(principal);
        return ResponseEntity.ok(ApiResponse.success("Workspace collections retrieved successfully", collections));
    }

    @PostMapping("/collections")
    public ResponseEntity<ApiResponse<WorkspaceCollectionDto>> createCollection(
            @Valid @RequestBody CreateWorkspaceCollectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceCollectionDto created = workspaceService.createCollection(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Workspace collection created successfully", created));
    }

    @GetMapping("/collections/{collectionId}")
    public ResponseEntity<ApiResponse<WorkspaceCollectionDto>> getCollection(
            @PathVariable String collectionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceCollectionDto collection = workspaceService.getCollection(principal, collectionId);
        return ResponseEntity.ok(ApiResponse.success("Workspace collection retrieved successfully", collection));
    }

    @PutMapping("/collections/{collectionId}")
    public ResponseEntity<ApiResponse<WorkspaceCollectionDto>> updateCollection(
            @PathVariable String collectionId,
            @Valid @RequestBody UpdateWorkspaceCollectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceCollectionDto updated = workspaceService.updateCollection(principal, collectionId, request);
        return ResponseEntity.ok(ApiResponse.success("Workspace collection updated successfully", updated));
    }

    @DeleteMapping("/collections/{collectionId}")
    public ResponseEntity<ApiResponse<Void>> deleteCollection(
            @PathVariable String collectionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        workspaceService.deleteCollection(principal, collectionId);
        return ResponseEntity.ok(ApiResponse.success("Workspace collection deleted successfully", null));
    }

    @PostMapping("/collections/{collectionId}/items")
    public ResponseEntity<ApiResponse<WorkspaceCollectionItemDto>> addResourceToCollection(
            @PathVariable String collectionId,
            @Valid @RequestBody AddResourceToCollectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceCollectionItemDto item = workspaceService.addResourceToCollection(principal, collectionId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Resource added to collection successfully", item));
    }

    @DeleteMapping("/collections/{collectionId}/items/{itemId}")
    public ResponseEntity<ApiResponse<Void>> removeResourceFromCollection(
            @PathVariable String collectionId,
            @PathVariable String itemId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        workspaceService.removeResourceFromCollection(principal, collectionId, itemId);
        return ResponseEntity.ok(ApiResponse.success("Resource removed from collection successfully", null));
    }

    @PutMapping("/collections/{collectionId}/reorder")
    public ResponseEntity<ApiResponse<Void>> reorderCollectionItems(
            @PathVariable String collectionId,
            @Valid @RequestBody ReorderCollectionItemsRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        workspaceService.reorderCollectionItems(principal, collectionId, request);
        return ResponseEntity.ok(ApiResponse.success("Collection items reordered successfully", null));
    }

    @PostMapping("/preferences")
    public ResponseEntity<ApiResponse<WorkspaceResourceItemDto>> togglePreference(
            @Valid @RequestBody ToggleResourcePreferenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceResourceItemDto updated = workspaceService.toggleResourcePreference(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Resource preference updated successfully", updated));
    }

    @GetMapping("/favorites")
    public ResponseEntity<ApiResponse<List<WorkspaceResourceItemDto>>> listFavorites(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<WorkspaceResourceItemDto> favorites = workspaceService.listFavorites(principal);
        return ResponseEntity.ok(ApiResponse.success("Favorite resources retrieved successfully", favorites));
    }

    @GetMapping("/pinned")
    public ResponseEntity<ApiResponse<List<WorkspaceResourceItemDto>>> listPinned(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<WorkspaceResourceItemDto> pinned = workspaceService.listPinned(principal);
        return ResponseEntity.ok(ApiResponse.success("Pinned resources retrieved successfully", pinned));
    }

    @GetMapping("/resources")
    public ResponseEntity<ApiResponse<List<WorkspaceResourceItemDto>>> searchResources(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) WorkspaceResourceType type,
            @RequestParam(required = false) Boolean favoriteOnly,
            @RequestParam(required = false) Boolean pinnedOnly,
            @RequestParam(required = false) WorkspaceSortOrder sort,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<WorkspaceResourceItemDto> items = workspaceService.searchWorkspaceResources(
                principal, query, type, favoriteOnly, pinnedOnly, sort);
        return ResponseEntity.ok(ApiResponse.success("Workspace resources retrieved successfully", items));
    }

    @GetMapping("/activity")
    public ResponseEntity<ApiResponse<List<WorkspaceActivityItemDto>>> getRecentActivity(
            @RequestParam(defaultValue = "20") int limit,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<WorkspaceActivityItemDto> activities = workspaceService.getRecentActivity(principal, limit);
        return ResponseEntity.ok(ApiResponse.success("Recent activity retrieved successfully", activities));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<WorkspaceUserSettingsDto>> getUserSettings(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceUserSettingsDto settings = workspaceService.getUserSettings(principal);
        return ResponseEntity.ok(ApiResponse.success("Workspace user settings retrieved successfully", settings));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<WorkspaceUserSettingsDto>> updateUserSettings(
            @Valid @RequestBody UpdateWorkspaceUserSettingsRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        WorkspaceUserSettingsDto updated = workspaceService.updateUserSettings(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Workspace user settings updated successfully", updated));
    }

    @PostMapping("/resources/{type}/{resourceId}/access")
    public ResponseEntity<ApiResponse<Void>> recordResourceAccess(
            @PathVariable WorkspaceResourceType type,
            @PathVariable String resourceId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        workspaceService.recordResourceAccess(principal, type, resourceId);
        return ResponseEntity.ok(ApiResponse.success("Resource access recorded successfully", null));
    }
}

