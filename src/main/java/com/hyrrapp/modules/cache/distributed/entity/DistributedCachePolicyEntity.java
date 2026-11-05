package com.hyrrapp.modules.cache.distributed.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "distributed_cache_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributedCachePolicyEntity {

    @Id
    @Column(name = "namespace", length = 100, nullable = false)
    private String namespace;

    @Column(name = "service_name", length = 100, nullable = false)
    private String serviceName;

    @Column(name = "domain", length = 100, nullable = false)
    private String domain;

    @Column(name = "canonical_source", length = 100, nullable = false)
    private String canonicalSource;

    @Column(name = "default_ttl_seconds", nullable = false)
    private Long defaultTtlSeconds;

    @Column(name = "max_ttl_seconds", nullable = false)
    private Long maxTtlSeconds;

    @Column(name = "jitter_ratio", precision = 4, scale = 2, nullable = false)
    private BigDecimal jitterRatio;

    @Column(name = "allow_negative_caching", nullable = false)
    private Boolean allowNegativeCaching;

    @Column(name = "negative_ttl_seconds", nullable = false)
    private Long negativeTtlSeconds;

    @Column(name = "tenant_isolated", nullable = false)
    private Boolean tenantIsolated;

    @Column(name = "eviction_eligible", nullable = false)
    private Boolean evictionEligible;

    @Column(name = "status", length = 32, nullable = false)
    private String status;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "ACTIVE";
        }
        if (this.defaultTtlSeconds == null) {
            this.defaultTtlSeconds = 300L;
        }
        if (this.maxTtlSeconds == null) {
            this.maxTtlSeconds = 3600L;
        }
        if (this.jitterRatio == null) {
            this.jitterRatio = new BigDecimal("0.15");
        }
        if (this.allowNegativeCaching == null) {
            this.allowNegativeCaching = false;
        }
        if (this.negativeTtlSeconds == null) {
            this.negativeTtlSeconds = 60L;
        }
        if (this.tenantIsolated == null) {
            this.tenantIsolated = true;
        }
        if (this.evictionEligible == null) {
            this.evictionEligible = true;
        }
    }
}

