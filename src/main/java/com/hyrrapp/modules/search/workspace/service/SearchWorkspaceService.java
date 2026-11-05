package com.hyrrapp.modules.search.workspace.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.workspace.dto.SearchWorkspaceDtos.*;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceResourceType;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceSortOrder;

import java.util.List;

public interface SearchWorkspaceService {

    WorkspaceOverviewDto getWorkspaceOverview(UserPrincipal principal);

    List<WorkspaceCollectionDto> listCollections(UserPrincipal principal);

    WorkspaceCollectionDto getCollection(UserPrincipal principal, String collectionId);

    WorkspaceCollectionDto createCollection(UserPrincipal principal, CreateWorkspaceCollectionRequest request);

    WorkspaceCollectionDto updateCollection(UserPrincipal principal, String collectionId, UpdateWorkspaceCollectionRequest request);

    void deleteCollection(UserPrincipal principal, String collectionId);

    WorkspaceCollectionItemDto addResourceToCollection(UserPrincipal principal, String collectionId, AddResourceToCollectionRequest request);

    void removeResourceFromCollection(UserPrincipal principal, String collectionId, String itemId);

    void reorderCollectionItems(UserPrincipal principal, String collectionId, ReorderCollectionItemsRequest request);

    WorkspaceResourceItemDto toggleResourcePreference(UserPrincipal principal, ToggleResourcePreferenceRequest request);

    List<WorkspaceResourceItemDto> listFavorites(UserPrincipal principal);

    List<WorkspaceResourceItemDto> listPinned(UserPrincipal principal);

    List<WorkspaceResourceItemDto> searchWorkspaceResources(
            UserPrincipal principal,
            String query,
            WorkspaceResourceType type,
            Boolean favoriteOnly,
            Boolean pinnedOnly,
            WorkspaceSortOrder sort
    );

    List<WorkspaceActivityItemDto> getRecentActivity(UserPrincipal principal, int limit);

    WorkspaceUserSettingsDto getUserSettings(UserPrincipal principal);

    WorkspaceUserSettingsDto updateUserSettings(UserPrincipal principal, UpdateWorkspaceUserSettingsRequest request);

    void recordResourceAccess(UserPrincipal principal, WorkspaceResourceType resourceType, String resourceId);
}

