package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "app_ops_readiness_assessments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsReadinessAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 64)
    private String assessmentId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "release_version", nullable = false, length = 64)
    private String releaseVersion;

    @Column(name = "environment", nullable = false, length = 32)
    private String environment; // PRODUCTION, STAGING

    @Column(name = "lifecycle_status", nullable = false, length = 40)
    private String lifecycleStatus; // DRAFT, IN_REVIEW, BLOCKED, APPROVED, REJECTED, EXCEPTION_APPROVED, SUPERSEDED

    @Column(name = "readiness_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal readinessScore;

    @Column(name = "total_items", nullable = false)
    private Integer totalItems;

    @Column(name = "passed_items", nullable = false)
    private Integer passedItems;

    @Column(name = "failed_items", nullable = false)
    private Integer failedItems;

    @Column(name = "blocking_failures", nullable = false)
    private Integer blockingFailures;

    @Column(name = "pending_reviews", nullable = false)
    private Integer pendingReviews;

    @Column(name = "assessed_by", nullable = false, length = 255)
    private String assessedBy;

    @Column(name = "approved_by", length = 255)
    private String approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OpsReadinessItemResultEntity> results = new ArrayList<>();

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (environment == null) environment = "PRODUCTION";
        if (lifecycleStatus == null) lifecycleStatus = "IN_REVIEW";
        if (readinessScore == null) readinessScore = BigDecimal.ZERO;
        if (totalItems == null) totalItems = 0;
        if (passedItems == null) passedItems = 0;
        if (failedItems == null) failedItems = 0;
        if (blockingFailures == null) blockingFailures = 0;
        if (pendingReviews == null) pendingReviews = 0;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

