package com.hyrrapp.search.workspace.service;

import com.hyrrapp.search.workspace.dto.SearchWorkspaceDtos.*;
import com.hyrrapp.search.workspace.enums.WorkspaceResourceType;
import com.hyrrapp.search.workspace.enums.WorkspaceSortOrder;

import java.util.List;

public interface SearchWorkspaceService {

    WorkspaceOverviewDto getWorkspaceOverview(Long userId);

    List<WorkspaceCollectionDto> listCollections(Long userId);

    WorkspaceCollectionDto getCollection(Long userId, String collectionId);

    WorkspaceCollectionDto createCollection(Long userId, CreateWorkspaceCollectionRequest request);

    WorkspaceCollectionDto updateCollection(Long userId, String collectionId, UpdateWorkspaceCollectionRequest request);

    void deleteCollection(Long userId, String collectionId);

    WorkspaceCollectionItemDto addResourceToCollection(Long userId, String collectionId, AddResourceToCollectionRequest request);

    void removeResourceFromCollection(Long userId, String collectionId, String itemId);

    void reorderCollectionItems(Long userId, String collectionId, ReorderCollectionItemsRequest request);

    WorkspaceResourceItemDto toggleResourcePreference(Long userId, ToggleResourcePreferenceRequest request);

    List<WorkspaceResourceItemDto> listFavorites(Long userId);

    List<WorkspaceResourceItemDto> listPinned(Long userId);

    List<WorkspaceResourceItemDto> searchWorkspaceResources(
            Long userId,
            String query,
            WorkspaceResourceType type,
            Boolean favoriteOnly,
            Boolean pinnedOnly,
            WorkspaceSortOrder sort
    );

    List<WorkspaceActivityItemDto> getRecentActivity(Long userId, int limit);

    WorkspaceUserSettingsDto getUserSettings(Long userId);

    WorkspaceUserSettingsDto updateUserSettings(Long userId, UpdateWorkspaceUserSettingsRequest request);

    void recordResourceAccess(Long userId, WorkspaceResourceType resourceType, String resourceId);
}

