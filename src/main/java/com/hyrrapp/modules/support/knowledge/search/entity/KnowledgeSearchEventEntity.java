package com.hyrrapp.modules.support.knowledge.search.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_search_events",
        indexes = {
                @Index(name = "idx_skse_event_id", columnList = "event_id"),
                @Index(name = "idx_skse_company_id", columnList = "company_id"),
                @Index(name = "idx_skse_context_type", columnList = "context_type"),
                @Index(name = "idx_skse_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeSearchEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "user_id", length = 64)
    private String userId;

    @Column(name = "user_role", nullable = false, length = 64)
    private String userRole;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "anonymized_query_hash", nullable = false, length = 128)
    private String anonymizedQueryHash;

    @Column(name = "sanitized_query_preview", length = 128)
    private String sanitizedQueryPreview;

    @Column(name = "extracted_intent", length = 64)
    private String extractedIntent;

    @Column(name = "context_type", nullable = false, length = 64)
    @Builder.Default
    private String contextType = "HELP_CENTER_SEARCH";

    @Column(name = "result_count", nullable = false)
    @Builder.Default
    private Integer resultCount = 0;

    @Column(name = "top_article_id", length = 64)
    private String topArticleId;

    @Column(name = "ai_assisted", nullable = false)
    @Builder.Default
    private Boolean aiAssisted = false;

    @Column(name = "execution_time_ms", nullable = false)
    @Builder.Default
    private Long executionTimeMs = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

