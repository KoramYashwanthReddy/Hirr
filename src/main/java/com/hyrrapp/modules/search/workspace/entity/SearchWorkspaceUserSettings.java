package com.hyrrapp.modules.search.workspace.entity;

import com.hyrrapp.modules.search.workspace.enums.WorkspaceSortOrder;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceViewMode;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_workspace_user_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchWorkspaceUserSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    @Builder.Default
    private Long tenantId = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_view", nullable = false, length = 50)
    @Builder.Default
    private WorkspaceViewMode defaultView = WorkspaceViewMode.OVERVIEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_sort", nullable = false, length = 50)
    @Builder.Default
    private WorkspaceSortOrder preferredSort = WorkspaceSortOrder.LAST_ACCESSED_DESC;

    @Column(name = "default_collection_id", length = 64)
    private String defaultCollectionId;

    @Column(name = "compact_view", nullable = false)
    @Builder.Default
    private Boolean compactView = false;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (defaultView == null) defaultView = WorkspaceViewMode.OVERVIEW;
        if (preferredSort == null) preferredSort = WorkspaceSortOrder.LAST_ACCESSED_DESC;
        if (compactView == null) compactView = false;
    }
}

