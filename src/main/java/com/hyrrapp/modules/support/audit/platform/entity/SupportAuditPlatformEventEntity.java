package com.hyrrapp.modules.support.audit.platform.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_audit_platform_events", indexes = {
        @Index(name = "idx_sape_event_id", columnList = "eventId"),
        @Index(name = "idx_sape_category_created", columnList = "eventCategory, createdAt DESC"),
        @Index(name = "idx_sape_actor_created", columnList = "actorEmail, createdAt DESC"),
        @Index(name = "idx_sape_target", columnList = "targetResourceType, targetResourceId"),
        @Index(name = "idx_sape_company_scope", columnList = "companyScope, createdAt DESC"),
        @Index(name = "idx_sape_chain", columnList = "chainPartitionKey, chainSequence"),
        @Index(name = "idx_sape_correlation", columnList = "requestCorrelationId")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAuditPlatformEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "event_category", nullable = false, length = 64)
    private String eventCategory;

    @Column(name = "actor_type", nullable = false, length = 32)
    @Builder.Default
    private String actorType = "USER";

    @Column(name = "actor_id", length = 64)
    private String actorId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "company_scope", nullable = false, length = 128)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "target_resource_type", nullable = false, length = 64)
    private String targetResourceType;

    @Column(name = "target_resource_id", nullable = false, length = 255)
    private String targetResourceId;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "outcome", nullable = false, length = 32)
    @Builder.Default
    private String outcome = "SUCCESS";

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "request_correlation_id", length = 128)
    private String requestCorrelationId;

    @Column(name = "source_ip", length = 64)
    private String sourceIp;

    @Column(name = "diff_json", columnDefinition = "TEXT")
    private String diffJson;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "chain_partition_key", nullable = false, length = 64)
    @Builder.Default
    private String chainPartitionKey = "GLOBAL";

    @Column(name = "chain_sequence", nullable = false)
    @Builder.Default
    private Long chainSequence = 1L;

    @Column(name = "previous_record_hash", nullable = false, length = 64)
    private String previousRecordHash;

    @Column(name = "integrity_hash", nullable = false, length = 64)
    private String integrityHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.chainPartitionKey == null || this.chainPartitionKey.isBlank()) {
            this.chainPartitionKey = "GLOBAL";
        }
    }

    @PreUpdate
    public void onPreUpdate() {
        throw new UnsupportedOperationException("Support audit platform log entries are strictly immutable and cannot be updated.");
    }

    @PreRemove
    public void onPreRemove() {
        throw new UnsupportedOperationException("Support audit platform log entries are strictly immutable and cannot be deleted.");
    }
}

