package com.hyrrapp.modules.support.job.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_job_retry_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobRetryPolicyEntity {

    @Id
    @Column(name = "policy_id", length = 64)
    private String policyId;

    @Column(name = "name", length = 100, nullable = false, unique = true)
    private String name;

    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts;

    @Column(name = "initial_delay_seconds", nullable = false)
    private Long initialDelaySeconds;

    @Column(name = "backoff_multiplier", nullable = false)
    private Double backoffMultiplier;

    @Column(name = "max_delay_seconds", nullable = false)
    private Long maxDelaySeconds;

    @Column(name = "jitter_percent", nullable = false)
    private Double jitterPercent;

    @Column(name = "retryable_error_categories", columnDefinition = "TEXT")
    private String retryableErrorCategories;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // ACTIVE, INACTIVE

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (maxAttempts == null) maxAttempts = 3;
        if (initialDelaySeconds == null) initialDelaySeconds = 5L;
        if (backoffMultiplier == null) backoffMultiplier = 2.0;
        if (maxDelaySeconds == null) maxDelaySeconds = 3600L;
        if (jitterPercent == null) jitterPercent = 15.0;
        if (status == null) status = "ACTIVE";
        if (version == null) version = 1;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

