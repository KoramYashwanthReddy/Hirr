package com.hyrrapp.modules.support.knowledge.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_categories",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_skc_category_id", columnNames = {"category_id"}),
                @UniqueConstraint(name = "uk_skc_slug", columnNames = {"slug"})
        },
        indexes = {
                @Index(name = "idx_skc_cat_id", columnList = "category_id"),
                @Index(name = "idx_skc_slug", columnList = "slug"),
                @Index(name = "idx_skc_parent", columnList = "parent_category_id"),
                @Index(name = "idx_skc_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeCategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_id", nullable = false, unique = true, length = 64)
    private String categoryId;

    @Column(name = "slug", nullable = false, unique = true, length = 192)
    private String slug;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "parent_category_id", length = 64)
    private String parentCategoryId;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private int displayOrder = 0;

    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private String scopeType = "GLOBAL";

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "created_by", nullable = false, length = 128)
    @Builder.Default
    private String createdBy = "SYSTEM_BOOTSTRAP";

    @Column(name = "updated_by", nullable = false, length = 128)
    @Builder.Default
    private String updatedBy = "SYSTEM_BOOTSTRAP";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
