package com.hyrrapp.modules.support.knowledge.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_context_mappings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_skcm_mapping_id", columnNames = {"mapping_id"})
        },
        indexes = {
                @Index(name = "idx_skcm_mapping_id", columnList = "mapping_id"),
                @Index(name = "idx_skcm_context_id", columnList = "context_id"),
                @Index(name = "idx_skcm_article_id", columnList = "article_id"),
                @Index(name = "idx_skcm_target_role", columnList = "target_role"),
                @Index(name = "idx_skcm_active", columnList = "is_active")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeContextMappingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mapping_id", nullable = false, unique = true, length = 64)
    private String mappingId;

    @Column(name = "context_id", nullable = false, length = 64)
    private String contextId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "target_role", length = 64)
    private String targetRole;

    @Column(name = "priority_weight", nullable = false)
    @Builder.Default
    private int priorityWeight = 50;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "description", length = 256)
    private String description;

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

