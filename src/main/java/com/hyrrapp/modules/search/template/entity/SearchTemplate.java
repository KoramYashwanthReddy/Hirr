package com.hyrrapp.modules.search.template.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Authoritative entity for reusable search templates (Module 73).
 */
@Entity
@Table(
        name = "search_templates",
        indexes = {
                @Index(name = "idx_search_templates_user_cat", columnList = "user_id, category"),
                @Index(name = "idx_search_templates_user_domain", columnList = "user_id, domain"),
                @Index(name = "idx_search_templates_user_updated", columnList = "user_id, updated_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_id", nullable = false, unique = true, length = 64)
    private String templateId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Builder.Default
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 0L;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Builder.Default
    @Column(name = "category", nullable = false, length = 100)
    private String category = "GENERAL";

    @Column(name = "tags_json", columnDefinition = "TEXT")
    private String tagsJson;

    @Builder.Default
    @Column(name = "domain", nullable = false, length = 50)
    private String domain = "JOB";

    @Column(name = "query_definition_json", nullable = false, columnDefinition = "TEXT")
    private String queryDefinitionJson;

    @Builder.Default
    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @Builder.Default
    @Column(name = "usage_count", nullable = false)
    private Integer usageCount = 0;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @Builder.Default
    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (templateId == null) {
            templateId = "tmpl_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

