package com.hyrrapp.modules.support.knowledge.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_article_revisions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_skar_article_revision", columnNames = {"article_id", "revision_number"}),
                @UniqueConstraint(name = "uk_skar_revision_id", columnNames = {"revision_id"})
        },
        indexes = {
                @Index(name = "idx_skar_article_id", columnList = "article_id, revision_number DESC"),
                @Index(name = "idx_skar_revision_id", columnList = "revision_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeArticleRevisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "revision_id", nullable = false, unique = true, length = 64)
    private String revisionId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "revision_number", nullable = false)
    private int revisionNumber;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "article_type", nullable = false, length = 64)
    private String articleType;

    @Column(name = "visibility_scope", nullable = false, length = 32)
    private String visibilityScope;

    @Column(name = "category_id", length = 64)
    private String categoryId;

    @Column(name = "tags_csv", length = 512)
    private String tagsCsv;

    @Column(name = "language_code", nullable = false, length = 16)
    @Builder.Default
    private String languageCode = "en";

    @Column(name = "author_id", nullable = false, length = 128)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 128)
    private String authorName;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "restored_from_revision")
    private Integer restoredFromRevision;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
