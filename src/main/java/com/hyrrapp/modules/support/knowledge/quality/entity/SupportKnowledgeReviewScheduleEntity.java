package com.hyrrapp.modules.support.knowledge.quality.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_review_schedules",
        indexes = {
                @Index(name = "idx_skrs_article_id", columnList = "article_id"),
                @Index(name = "idx_skrs_due_at", columnList = "next_review_due_at"),
                @Index(name = "idx_skrs_status", columnList = "review_status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeReviewScheduleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "schedule_id", nullable = false, unique = true, length = 64)
    private String scheduleId;

    @Column(name = "article_id", nullable = false, unique = true, length = 64)
    private String articleId;

    @Column(name = "review_interval_days", nullable = false)
    @Builder.Default
    private int reviewIntervalDays = 90;

    @Column(name = "last_reviewed_at")
    private LocalDateTime lastReviewedAt;

    @Column(name = "last_audit_id", length = 64)
    private String lastAuditId;

    @Column(name = "next_review_due_at", nullable = false)
    private LocalDateTime nextReviewDueAt;

    @Column(name = "responsible_team", length = 64)
    @Builder.Default
    private String responsibleTeam = "KNOWLEDGE_MANAGEMENT";

    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private String reviewStatus = "CURRENT"; // CURRENT, DUE_SOON, OVERDUE, UNDER_REVIEW

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

