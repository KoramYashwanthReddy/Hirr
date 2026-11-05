package com.hyrrapp.modules.cache.distributed.entity;

import com.hyrrapp.modules.cache.distributed.enums.InvalidationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "distributed_cache_invalidation_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributedCacheInvalidationEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invalidation_id", length = 64, nullable = false, unique = true)
    private String invalidationId;

    @Column(name = "namespace", length = 100, nullable = false)
    private String namespace;

    @Column(name = "cache_key_pattern", length = 255, nullable = false)
    private String cacheKeyPattern;

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Column(name = "resource_type", length = 100)
    private String resourceType;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(name = "resource_version")
    private Long resourceVersion;

    @Column(name = "reason", length = 255, nullable = false)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private InvalidationStatus status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "triggered_by", length = 128, nullable = false)
    private String triggeredBy;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    public void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = InvalidationStatus.PENDING;
        }
    }
}

