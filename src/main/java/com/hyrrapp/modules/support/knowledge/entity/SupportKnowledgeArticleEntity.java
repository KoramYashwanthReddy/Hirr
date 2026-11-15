package com.hyrrapp.modules.support.knowledge.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_articles",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ska_article_id", columnNames = {"article_id"}),
                @UniqueConstraint(name = "uk_ska_slug", columnNames = {"slug"})
        },
        indexes = {
                @Index(name = "idx_ska_article_id", columnList = "article_id"),
                @Index(name = "idx_ska_slug", columnList = "slug"),
                @Index(name = "idx_ska_lifecycle", columnList = "lifecycle_state"),
                @Index(name = "idx_ska_visibility", columnList = "visibility_scope"),
                @Index(name = "idx_ska_type", columnList = "article_type"),
                @Index(name = "idx_ska_scope", columnList = "scope_type, scope_id"),
                @Index(name = "idx_ska_published_at", columnList = "published_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeArticleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "article_id", nullable = false, unique = true, length = 64)
    private String articleId;

    @Column(name = "slug", nullable = false, unique = true, length = 192)
    private String slug;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "article_type", nullable = false, length = 64)
    @Builder.Default
    private String articleType = "GENERAL_GUIDE";

    @Column(name = "lifecycle_state", nullable = false, length = 32)
    @Builder.Default
    private String lifecycleState = "DRAFT";

    @Column(name = "visibility_scope", nullable = false, length = 32)
    @Builder.Default
    private String visibilityScope = "INTERNAL_SUPPORT";

    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private String scopeType = "GLOBAL";

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "primary_category", nullable = false, length = 128)
    @Builder.Default
    private String primaryCategory = "GENERAL";

    @Column(name = "tags_csv", length = 512)
    private String tagsCsv;

    @Column(name = "language_code", nullable = false, length = 16)
    @Builder.Default
    private String languageCode = "en";

    @Column(name = "estimated_read_time_minutes", nullable = false)
    @Builder.Default
    private int estimatedReadTimeMinutes = 3;

    @Column(name = "view_count", nullable = false)
    @Builder.Default
    private int viewCount = 0;

    @Column(name = "author_id", nullable = false, length = 128)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 128)
    private String authorName;

    @Column(name = "last_modified_by", nullable = false, length = 128)
    private String lastModifiedBy;

    @Column(name = "published_by", length = 128)
    private String publishedBy;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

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

