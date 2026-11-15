package com.hyrrapp.modules.support.knowledge.quality.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_article_feedback",
        indexes = {
                @Index(name = "idx_skaf_article_id", columnList = "article_id"),
                @Index(name = "idx_skaf_review_status", columnList = "review_status"),
                @Index(name = "idx_skaf_category", columnList = "feedback_category"),
                @Index(name = "idx_skaf_created_at", columnList = "created_at DESC"),
                @Index(name = "idx_skaf_user_article", columnList = "user_id, article_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeArticleFeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feedback_id", nullable = false, unique = true, length = 64)
    private String feedbackId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "revision_number", nullable = false)
    @Builder.Default
    private int revisionNumber = 1;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_email", length = 128)
    private String userEmail;

    @Column(name = "user_role", length = 64)
    private String userRole;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "is_helpful", nullable = false)
    private boolean isHelpful;

    @Column(name = "feedback_category", nullable = false, length = 64)
    private String feedbackCategory;

    @Column(name = "comment_text", columnDefinition = "TEXT")
    private String commentText;

    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private String reviewStatus = "NEW";

    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "moderation_notes", columnDefinition = "TEXT")
    private String moderationNotes;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

