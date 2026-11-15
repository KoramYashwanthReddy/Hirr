package com.hyrrapp.modules.support.reply.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_troubleshooting_recommendations",
        indexes = {
                @Index(name = "idx_satr_recommendation_id", columnList = "recommendation_id"),
                @Index(name = "idx_satr_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_satr_decision_status", columnList = "decision_status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiTroubleshootingRecommendationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recommendation_id", nullable = false, unique = true, length = 64)
    private String recommendationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "steps_to_perform", columnDefinition = "TEXT")
    private String stepsToPerform;

    @Column(name = "expected_observation", columnDefinition = "TEXT")
    private String expectedObservation;

    @Column(name = "evidence_to_collect", columnDefinition = "TEXT")
    private String evidenceToCollect;

    @Column(name = "referenced_article_id", length = 64)
    private String referencedArticleId;

    @Column(name = "is_previously_attempted", nullable = false)
    @Builder.Default
    private Boolean isPreviouslyAttempted = false;

    @Column(name = "is_destructive", nullable = false)
    @Builder.Default
    private Boolean isDestructive = false;

    @Column(name = "decision_status", nullable = false, length = 32)
    @Builder.Default
    private String decisionStatus = "PENDING"; // PENDING, ACCEPTED, REJECTED, EXECUTED

    @Column(name = "reviewed_by_user_id", length = 64)
    private String reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", length = 500)
    private String reviewNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

