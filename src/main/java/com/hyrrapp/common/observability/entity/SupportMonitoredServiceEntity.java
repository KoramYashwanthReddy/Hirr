package com.hyrrapp.common.observability.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting monitored service status, readiness, liveness and failure counters (Module 107).
 */
@Entity
@Table(name = "support_monitored_services")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportMonitoredServiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_id", nullable = false, unique = true, length = 64)
    private String serviceId;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(name = "service_type", nullable = false, length = 64)
    @Builder.Default
    private String serviceType = "INTERNAL_SERVICE";

    @Column(name = "environment", nullable = false, length = 32)
    @Builder.Default
    private String environment = "production";

    @Column(name = "version", nullable = false, length = 32)
    @Builder.Default
    private String version = "1.0.0";

    @Column(name = "health_status", nullable = false, length = 32)
    @Builder.Default
    private String healthStatus = "HEALTHY";

    @Column(name = "readiness_status", nullable = false, length = 32)
    @Builder.Default
    private String readinessStatus = "READY";

    @Column(name = "liveness_status", nullable = false, length = 32)
    @Builder.Default
    private String livenessStatus = "ALIVE";

    @Column(name = "consecutive_failures", nullable = false)
    @Builder.Default
    private Integer consecutiveFailures = 0;

    @Column(name = "dependency_summary", columnDefinition = "TEXT")
    private String dependencySummary;

    @Column(name = "last_check_at")
    private OffsetDateTime lastCheckAt;

    @Column(name = "last_failure_at")
    private OffsetDateTime lastFailureAt;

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

