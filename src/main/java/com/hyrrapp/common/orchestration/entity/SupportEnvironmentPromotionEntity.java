package com.hyrrapp.common.orchestration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_environment_promotions")
public class SupportEnvironmentPromotionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "promotion_id", nullable = false, unique = true, length = 64)
    private String promotionId;

    @Column(name = "artifact_id", nullable = false, length = 64)
    private String artifactId;

    @Column(name = "image_digest", nullable = false, length = 64)
    private String imageDigest;

    @Column(name = "source_environment", nullable = false, length = 64)
    private String sourceEnvironment;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment;

    @Column(name = "promotion_strategy", nullable = false, length = 64)
    private String promotionStrategy;

    @Column(name = "initiated_by", nullable = false, length = 128)
    private String initiatedBy;

    @Column(name = "approved_by", length = 128)
    private String approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "previous_image_digest", length = 64)
    private String previousImageDigest;

    @Column(name = "verification_passed", nullable = false)
    private Boolean verificationPassed;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "correlation_id", nullable = false, length = 64)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}

