package com.hyrrapp.modules.support.reply.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_reply_drafts",
        indexes = {
                @Index(name = "idx_sard_draft_id", columnList = "draft_id"),
                @Index(name = "idx_sard_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_sard_status", columnList = "status"),
                @Index(name = "idx_sard_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiReplyDraftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "draft_id", nullable = false, unique = true, length = 64)
    private String draftId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "creator_user_id", nullable = false, length = 64)
    private String creatorUserId;

    @Column(name = "creator_role", nullable = false, length = 64)
    private String creatorRole;

    @Column(name = "draft_content", nullable = false, columnDefinition = "TEXT")
    private String draftContent;

    @Column(name = "refinement_type", length = 64)
    private String refinementType;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "READY"; // GENERATING, READY, FAILED, INSERTED, DISCARDED

    @Column(name = "referenced_article_ids", length = 256)
    private String referencedArticleIds;

    @Column(name = "ai_assisted", nullable = false)
    @Builder.Default
    private Boolean aiAssisted = true;

    @Column(name = "execution_time_ms", nullable = false)
    @Builder.Default
    private Long executionTimeMs = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

