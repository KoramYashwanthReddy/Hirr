package com.hyrrapp.modules.support.knowledge.search.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_recommendation_feedback",
        indexes = {
                @Index(name = "idx_skrf_article_id", columnList = "article_id"),
                @Index(name = "idx_skrf_feedback_type", columnList = "feedback_type"),
                @Index(name = "idx_skrf_context_type", columnList = "context_type"),
                @Index(name = "idx_skrf_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeRecommendationFeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feedback_id", nullable = false, unique = true, length = 64)
    private String feedbackId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "article_title", length = 256)
    private String articleTitle;

    @Column(name = "context_type", nullable = false, length = 64)
    private String contextType;

    @Column(name = "feedback_type", nullable = false, length = 32)
    private String feedbackType; // HELPFUL, NOT_HELPFUL, IRRELEVANT, DEFLECTED_TICKET

    @Column(name = "rating")
    private Integer rating;

    @Column(name = "feedback_notes", length = 500)
    private String feedbackNotes;

    @Column(name = "actor_user_id", length = 64)
    private String actorUserId;

    @Column(name = "actor_role", nullable = false, length = 64)
    private String actorRole;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

