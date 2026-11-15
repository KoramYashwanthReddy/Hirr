package com.hyrrapp.modules.support.knowledge.quality.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_quality_audits",
        indexes = {
                @Index(name = "idx_skqa_article_id", columnList = "article_id"),
                @Index(name = "idx_skqa_audit_status", columnList = "audit_status"),
                @Index(name = "idx_skqa_auditor", columnList = "auditor_id"),
                @Index(name = "idx_skqa_completed_at", columnList = "completed_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeQualityAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_id", nullable = false, unique = true, length = 64)
    private String auditId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "revision_number", nullable = false)
    @Builder.Default
    private int revisionNumber = 1;

    @Column(name = "audit_type", nullable = false, length = 64)
    @Builder.Default
    private String auditType = "PERIODIC_REVIEW";

    @Column(name = "auditor_id", nullable = false, length = 128)
    private String auditorId;

    @Column(name = "auditor_name", nullable = false, length = 128)
    private String auditorName;

    @Column(name = "audit_status", nullable = false, length = 32)
    @Builder.Default
    private String auditStatus = "DRAFT";

    @Column(name = "checklist_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String checklistJson = "[]";

    @Column(name = "total_score", nullable = false)
    @Builder.Default
    private int totalScore = 0;

    @Column(name = "conclusion_notes", columnDefinition = "TEXT")
    private String conclusionNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

