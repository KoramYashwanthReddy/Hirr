package com.hyrrapp.common.resilience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting configurable resilience policies (Module 108).
 */
@Entity
@Table(name = "support_resilience_policies")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportResiliencePolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "dependency_id", nullable = false, length = 64)
    private String dependencyId;

    @Column(name = "operation_category", nullable = false, length = 64)
    @Builder.Default
    private String operationCategory = "DEFAULT";

    @Column(name = "connect_timeout_ms", nullable = false)
    @Builder.Default
    private Integer connectTimeoutMs = 1000;

    @Column(name = "response_timeout_ms", nullable = false)
    @Builder.Default
    private Integer responseTimeoutMs = 2000;

    @Column(name = "overall_deadline_ms", nullable = false)
    @Builder.Default
    private Integer overallDeadlineMs = 3500;

    @Column(name = "retry_enabled", nullable = false)
    @Builder.Default
    private Boolean retryEnabled = true;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 3;

    @Column(name = "initial_backoff_ms", nullable = false)
    @Builder.Default
    private Integer initialBackoffMs = 100;

    @Column(name = "max_backoff_ms", nullable = false)
    @Builder.Default
    private Integer maxBackoffMs = 1000;

    @Column(name = "circuit_breaker_enabled", nullable = false)
    @Builder.Default
    private Boolean circuitBreakerEnabled = true;

    @Column(name = "failure_rate_threshold", nullable = false)
    @Builder.Default
    private Double failureRateThreshold = 50.0;

    @Column(name = "slow_call_threshold_ms", nullable = false)
    @Builder.Default
    private Integer slowCallThresholdMs = 1500;

    @Column(name = "open_duration_seconds", nullable = false)
    @Builder.Default
    private Integer openDurationSeconds = 30;

    @Column(name = "half_open_permits", nullable = false)
    @Builder.Default
    private Integer halfOpenPermits = 3;

    @Column(name = "bulkhead_max_concurrent", nullable = false)
    @Builder.Default
    private Integer bulkheadMaxConcurrent = 25;

    @Column(name = "fallback_strategy", nullable = false, length = 64)
    @Builder.Default
    private String fallbackStrategy = "FAIL_FAST";

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "created_by", nullable = false, length = 128)
    @Builder.Default
    private String createdBy = "system";

    @Column(name = "updated_by", nullable = false, length = 128)
    @Builder.Default
    private String updatedBy = "system";

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

