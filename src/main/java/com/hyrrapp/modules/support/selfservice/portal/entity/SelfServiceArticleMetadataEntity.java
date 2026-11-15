package com.hyrrapp.modules.support.selfservice.portal.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_self_service_article_metadata")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceArticleMetadataEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "article_id", nullable = false, unique = true, length = 64)
    private String articleId;

    @Column(name = "supported_feature", nullable = false, length = 128)
    @Builder.Default
    private String supportedFeature = "GENERAL_SUPPORT";

    @Column(name = "intended_audience", nullable = false, length = 64)
    @Builder.Default
    private String intendedAudience = "ALL_USERS";

    @Column(name = "related_article_ids_csv", length = 512)
    private String relatedArticleIdsCsv;

    @Column(name = "applicable_product_version", length = 64)
    @Builder.Default
    private String applicableProductVersion = "2026.11";

    @Column(name = "reviewer_id", length = 128)
    private String reviewerId;

    @Column(name = "reviewer_name", length = 128)
    private String reviewerName;

    @Column(name = "last_reviewed_at")
    private Instant lastReviewedAt;

    @Column(name = "next_review_due_at")
    private Instant nextReviewDueAt;

    @Column(name = "review_outcome", length = 64)
    @Builder.Default
    private String reviewOutcome = "APPROVED";

    @Column(name = "required_corrections", columnDefinition = "TEXT")
    private String requiredCorrections;

    @Column(name = "related_incident_ref", length = 64)
    private String relatedIncidentRef;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

