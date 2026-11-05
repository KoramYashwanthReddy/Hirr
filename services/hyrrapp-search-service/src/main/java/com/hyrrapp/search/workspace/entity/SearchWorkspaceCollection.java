package com.hyrrapp.search.workspace.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "search_workspace_collections",
        indexes = {
                @Index(name = "idx_workspace_cols_user_updated", columnList = "user_id, updated_at DESC"),
                @Index(name = "idx_workspace_cols_tenant_user", columnList = "tenant_id, user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchWorkspaceCollection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collection_id", nullable = false, unique = true, length = 64)
    private String collectionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    @Builder.Default
    private Long tenantId = 0L;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "color", length = 30)
    @Builder.Default
    private String color = "#0A66C2";

    @Column(name = "icon", length = 50)
    @Builder.Default
    private String icon = "folder";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (version == null) version = 0L;
        if (tenantId == null) tenantId = 0L;
        if (color == null) color = "#0A66C2";
        if (icon == null) icon = "folder";
        if (collectionId == null || collectionId.isBlank()) {
            collectionId = "col_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
