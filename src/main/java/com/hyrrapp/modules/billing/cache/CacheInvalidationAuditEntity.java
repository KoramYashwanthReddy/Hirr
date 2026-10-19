package com.hyrrapp.modules.billing.cache;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_cache_invalidation_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheInvalidationAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invalidation_id", nullable = false, unique = true, length = 128)
    private String invalidationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "cache_category", nullable = false, length = 64)
    private CacheCategory cacheCategory;

    @Column(name = "cache_key_pattern", nullable = false, length = 255)
    private String cacheKeyPattern;

    @Column(name = "generation_token")
    private Long generationToken;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "status", nullable = false, length = 30)
    private String status; // PENDING, COMPLETED, FAILED

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "triggered_by", length = 128)
    private String triggeredBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "COMPLETED";
        }
    }
}
