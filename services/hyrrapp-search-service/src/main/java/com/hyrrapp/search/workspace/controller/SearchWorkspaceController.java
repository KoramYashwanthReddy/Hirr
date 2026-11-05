package com.hyrrapp.search.workspace.controller;

import com.hyrrapp.search.workspace.dto.SearchWorkspaceDtos.*;
import com.hyrrapp.search.workspace.enums.WorkspaceResourceType;
import com.hyrrapp.search.workspace.enums.WorkspaceSortOrder;
import com.hyrrapp.search.workspace.service.SearchWorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/workspace")
@RequiredArgsConstructor
public class SearchWorkspaceController {

    private final SearchWorkspaceService workspaceService;

    @GetMapping("/overview")
    public ResponseEntity<WorkspaceOverviewDto> getOverview(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(workspaceService.getWorkspaceOverview(userId));
    }

    @GetMapping("/collections")
    public ResponseEntity<List<WorkspaceCollectionDto>> listCollections(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(workspaceService.listCollections(userId));
    }

    @PostMapping("/collections")
    public ResponseEntity<WorkspaceCollectionDto> createCollection(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody CreateWorkspaceCollectionRequest request
    ) {
        WorkspaceCollectionDto created = workspaceService.createCollection(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/collections/{collectionId}")
    public ResponseEntity<WorkspaceCollectionDto> getCollection(
            @PathVariable String collectionId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(workspaceService.getCollection(userId, collectionId));
    }

    @PutMapping("/collections/{collectionId}")
    public ResponseEntity<WorkspaceCollectionDto> updateCollection(
            @PathVariable String collectionId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody UpdateWorkspaceCollectionRequest request
    ) {
        return ResponseEntity.ok(workspaceService.updateCollection(userId, collectionId, request));
    }

    @DeleteMapping("/collections/{collectionId}")
    public ResponseEntity<Void> deleteCollection(
            @PathVariable String collectionId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        workspaceService.deleteCollection(userId, collectionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/collections/{collectionId}/items")
    public ResponseEntity<WorkspaceCollectionItemDto> addResourceToCollection(
            @PathVariable String collectionId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody AddResourceToCollectionRequest request
    ) {
        WorkspaceCollectionItemDto item = workspaceService.addResourceToCollection(userId, collectionId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(item);
    }

    @DeleteMapping("/collections/{collectionId}/items/{itemId}")
    public ResponseEntity<Void> removeResourceFromCollection(
            @PathVariable String collectionId,
            @PathVariable String itemId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        workspaceService.removeResourceFromCollection(userId, collectionId, itemId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/collections/{collectionId}/reorder")
    public ResponseEntity<Void> reorderCollectionItems(
            @PathVariable String collectionId,
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody ReorderCollectionItemsRequest request
    ) {
        workspaceService.reorderCollectionItems(userId, collectionId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/preferences")
    public ResponseEntity<WorkspaceResourceItemDto> togglePreference(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody ToggleResourcePreferenceRequest request
    ) {
        return ResponseEntity.ok(workspaceService.toggleResourcePreference(userId, request));
    }

    @GetMapping("/favorites")
    public ResponseEntity<List<WorkspaceResourceItemDto>> listFavorites(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(workspaceService.listFavorites(userId));
    }

    @GetMapping("/pinned")
    public ResponseEntity<List<WorkspaceResourceItemDto>> listPinned(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(workspaceService.listPinned(userId));
    }

    @GetMapping("/resources")
    public ResponseEntity<List<WorkspaceResourceItemDto>> searchResources(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) WorkspaceResourceType type,
            @RequestParam(required = false) Boolean favoriteOnly,
            @RequestParam(required = false) Boolean pinnedOnly,
            @RequestParam(required = false) WorkspaceSortOrder sort
    ) {
        return ResponseEntity.ok(workspaceService.searchWorkspaceResources(
                userId, query, type, favoriteOnly, pinnedOnly, sort));
    }

    @GetMapping("/activity")
    public ResponseEntity<List<WorkspaceActivityItemDto>> getRecentActivity(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(workspaceService.getRecentActivity(userId, limit));
    }

    @GetMapping("/settings")
    public ResponseEntity<WorkspaceUserSettingsDto> getUserSettings(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId
    ) {
        return ResponseEntity.ok(workspaceService.getUserSettings(userId));
    }

    @PutMapping("/settings")
    public ResponseEntity<WorkspaceUserSettingsDto> updateUserSettings(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody UpdateWorkspaceUserSettingsRequest request
    ) {
        return ResponseEntity.ok(workspaceService.updateUserSettings(userId, request));
    }

    @PostMapping("/resources/{type}/{resourceId}/access")
    public ResponseEntity<Void> recordResourceAccess(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @PathVariable WorkspaceResourceType type,
            @PathVariable String resourceId
    ) {
        workspaceService.recordResourceAccess(userId, type, resourceId);
        return ResponseEntity.ok().build();
    }
}
