package com.hyrrapp.common.performance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_concurrency_locks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportConcurrencyLockEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "resource_id", nullable = false, unique = true, length = 128)
    private String resourceId;

    @Column(name = "resource_type", nullable = false, length = 64)
    private String resourceType;

    @Version
    @Column(name = "version_number", nullable = false)
    private Long versionNumber;

    @Column(name = "available_quota", nullable = false)
    private Integer availableQuota;

    @Column(name = "consumed_quota", nullable = false)
    private Integer consumedQuota;

    @Column(name = "last_idempotency_key", length = 128)
    private String lastIdempotencyKey;

    @Column(name = "last_locked_by", nullable = false, length = 128)
    private String lastLockedBy;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (versionNumber == null) versionNumber = 0L;
        if (availableQuota == null) availableQuota = 100;
        if (consumedQuota == null) consumedQuota = 0;
        if (lastLockedBy == null) lastLockedBy = "system";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

