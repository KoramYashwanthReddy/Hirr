package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_chain_partitions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditChainPartitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "partition_key", nullable = false, unique = true, length = 64)
    private String partitionKey;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "current_sequence", nullable = false)
    private Long currentSequence;

    @Column(name = "latest_hash", nullable = false, length = 64)
    private String latestHash;

    @Column(name = "last_event_at")
    private Instant lastEventAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
        if (currentSequence == null) {
            currentSequence = 0L;
        }
        if (latestHash == null) {
            latestHash = "0000000000000000000000000000000000000000000000000000000000000000";
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}
