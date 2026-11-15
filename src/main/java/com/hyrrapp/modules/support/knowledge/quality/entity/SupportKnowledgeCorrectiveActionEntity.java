package com.hyrrapp.modules.support.knowledge.quality.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_corrective_actions",
        indexes = {
                @Index(name = "idx_skca_article_id", columnList = "article_id"),
                @Index(name = "idx_skca_source", columnList = "source_type, source_id"),
                @Index(name = "idx_skca_status", columnList = "status"),
                @Index(name = "idx_skca_owner", columnList = "assigned_owner")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeCorrectiveActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_id", nullable = false, unique = true, length = 64)
    private String actionId;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "source_type", nullable = false, length = 64)
    private String sourceType; // AUDIT_FINDING, CONTENT_GAP, FEEDBACK_MODERATION

    @Column(name = "source_id", length = 64)
    private String sourceId;

    @Column(name = "article_id", length = 64)
    private String articleId;

    @Column(name = "assigned_owner", length = 128)
    private String assignedOwner;

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "MEDIUM"; // LOW, MEDIUM, HIGH, URGENT

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "verified_by", length = 128)
    private String verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

