package com.hyrrapp.modules.search.workspace.dto;

import com.hyrrapp.modules.search.workspace.enums.WorkspaceResourceType;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceSortOrder;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceViewMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

public final class SearchWorkspaceDtos {

    private SearchWorkspaceDtos() {}

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceOverviewDto {
        private long totalSavedSearches;
        private long totalTemplates;
        private long activeAlerts;
        private long totalReports;
        private long totalCollections;
        private long totalPinned;
        private long totalFavorites;

        private List<WorkspaceResourceItemDto> pinnedResources;
        private List<WorkspaceResourceItemDto> favoriteResources;
        private List<WorkspaceActivityItemDto> recentActivity;
        private List<WorkspaceCollectionDto> recentCollections;
        private WorkspaceUserSettingsDto settings;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceCollectionDto {
        private String collectionId;
        private String name;
        private String description;
        private String color;
        private String icon;
        private long itemCount;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<WorkspaceCollectionItemDto> items;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceCollectionItemDto {
        private String itemId;
        private String collectionId;
        private WorkspaceResourceType resourceType;
        private String resourceId;
        private Integer displayOrder;
        private String notes;
        private LocalDateTime addedAt;

        // Resolved metadata for immediate client display without secondary calls
        private String resolvedTitle;
        private String resolvedDescription;
        private String resolvedDomain;
        private String status;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateWorkspaceCollectionRequest {
        @NotBlank(message = "Collection name is required")
        @Size(max = 255, message = "Collection name must not exceed 255 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        private String color;
        private String icon;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateWorkspaceCollectionRequest {
        @NotBlank(message = "Collection name is required")
        @Size(max = 255, message = "Collection name must not exceed 255 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        private String color;
        private String icon;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AddResourceToCollectionRequest {
        @NotNull(message = "Resource type is required")
        private WorkspaceResourceType resourceType;

        @NotBlank(message = "Resource ID is required")
        private String resourceId;

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        private String notes;

        private Integer displayOrder;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReorderCollectionItemsRequest {
        @NotNull(message = "Item IDs in order are required")
        private List<String> itemIdsInOrder;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceResourceItemDto {
        private WorkspaceResourceType resourceType;
        private String resourceId;
        private String title;
        private String description;
        private String domain;
        private String category;
        private LocalDateTime createdAt;
        private LocalDateTime lastAccessedAt;
        private boolean favorite;
        private boolean pinned;
        private String status;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ToggleResourcePreferenceRequest {
        @NotNull(message = "Resource type is required")
        private WorkspaceResourceType resourceType;

        @NotBlank(message = "Resource ID is required")
        private String resourceId;

        private Boolean favorite;
        private Boolean pinned;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceUserSettingsDto {
        private WorkspaceViewMode defaultView;
        private WorkspaceSortOrder preferredSort;
        private String defaultCollectionId;
        private boolean compactView;
        private LocalDateTime updatedAt;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateWorkspaceUserSettingsRequest {
        private WorkspaceViewMode defaultView;
        private WorkspaceSortOrder preferredSort;
        private String defaultCollectionId;
        private Boolean compactView;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WorkspaceActivityItemDto {
        private String activityId;
        private String activityType;
        private String title;
        private String description;
        private LocalDateTime timestamp;
        private WorkspaceResourceType resourceType;
        private String resourceId;
    }
}

