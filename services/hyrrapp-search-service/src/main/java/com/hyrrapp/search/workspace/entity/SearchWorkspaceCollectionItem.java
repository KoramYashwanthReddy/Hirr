package com.hyrrapp.search.workspace.entity;

import com.hyrrapp.search.workspace.enums.WorkspaceResourceType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "search_workspace_collection_items",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_collection_resource", columnNames = {"collection_id", "resource_type", "resource_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchWorkspaceCollectionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, unique = true, length = 64)
    private String itemId;

    @Column(name = "collection_id", nullable = false, length = 64)
    private String collectionId;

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

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "added_at", nullable = false)
    private LocalDateTime addedAt;

    @PrePersist
    public void prePersist() {
        if (addedAt == null) {
            addedAt = LocalDateTime.now();
        }
        if (tenantId == null) {
            tenantId = 0L;
        }
        if (displayOrder == null) {
            displayOrder = 0;
        }
        if (itemId == null || itemId.isBlank()) {
            itemId = "item_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
    }
}
