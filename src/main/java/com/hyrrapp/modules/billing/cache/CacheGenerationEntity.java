package com.hyrrapp.modules.billing.cache;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_cache_generations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheGenerationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "cache_category", nullable = false, unique = true, length = 64)
    private CacheCategory cacheCategory;

    @Column(name = "current_generation", nullable = false)
    private Long currentGeneration;

    @Column(name = "last_invalidated_at", nullable = false)
    private LocalDateTime lastInvalidatedAt;

    @Column(name = "invalidated_by", length = 128)
    private String invalidatedBy;

    @Column(name = "invalidation_reason", length = 255)
    private String invalidationReason;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.currentGeneration == null) {
            this.currentGeneration = 1L;
        }
        if (this.lastInvalidatedAt == null) {
            this.lastInvalidatedAt = LocalDateTime.now();
        }
    }
}
