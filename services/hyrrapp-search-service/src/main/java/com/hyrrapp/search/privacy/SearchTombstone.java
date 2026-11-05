package com.hyrrapp.search.privacy;

import com.hyrrapp.search.document.SearchEntityType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted deletion tombstone record for HUSP (Module 44).
 * <p>
 * Ensures that entities deleted from authoritative PostgreSQL sources cannot be
 * resurrected in OpenSearch or search caches by delayed or out-of-order Kafka CDC events.
 */
@Entity
@Table(name = "search_tombstones", indexes = {
        @Index(name = "idx_tombstone_entity", columnList = "entity_type, entity_id"),
        @Index(name = "idx_tombstone_tenant", columnList = "tenant_id"),
        @Index(name = "idx_tombstone_expires", columnList = "expires_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchTombstone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private SearchEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Builder.Default
    @Column(name = "aggregate_version")
    private Long aggregateVersion = 0L;

    @Column(name = "deleted_at", nullable = false)
    private LocalDateTime deletedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "reason", length = 128)
    private String reason;
}

