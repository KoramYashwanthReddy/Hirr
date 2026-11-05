package com.hyrrapp.search.workspace.entity;

import com.hyrrapp.search.workspace.enums.WorkspaceResourceType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "search_workspace_resource_preferences",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_user_resource_pref", columnNames = {"user_id", "resource_type", "resource_id"})
        },
        indexes = {
                @Index(name = "idx_workspace_pref_user_fav", columnList = "user_id, is_favorite"),
                @Index(name = "idx_workspace_pref_user_pinned", columnList = "user_id, is_pinned"),
                @Index(name = "idx_workspace_pref_user_access", columnList = "user_id, last_accessed_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchWorkspaceResourcePreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    @Builder.Default
    private Long tenantId = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 50)
    private WorkspaceResourceType resourceType;

    @Column(name = "resource_id", nullable = false, length = 64)
    private String resourceId;

    @Column(name = "is_favorite", nullable = false)
    @Builder.Default
    private Boolean favorite = false;

    @Column(name = "is_pinned", nullable = false)
    @Builder.Default
    private Boolean pinned = false;

    @Column(name = "access_count", nullable = false)
    @Builder.Default
    private Integer accessCount = 0;

    @Column(name = "last_accessed_at")
    private LocalDateTime lastAccessedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (favorite == null) favorite = false;
        if (pinned == null) pinned = false;
        if (accessCount == null) accessCount = 0;
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
