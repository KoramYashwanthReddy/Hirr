package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_platform_events",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_audit_partition_sequence", columnNames = {"chain_partition_key", "chain_sequence"})
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditPlatformEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "event_category", nullable = false, length = 64)
    private String eventCategory;

    @Column(name = "schema_version", nullable = false, length = 20)
    private String schemaVersion;

    @Column(name = "actor_type", nullable = false, length = 32)
    private String actorType;

    @Column(name = "actor_id", length = 64)
    private String actorId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "target_resource_type", nullable = false, length = 64)
    private String targetResourceType;

    @Column(name = "target_resource_id", nullable = false, length = 255)
    private String targetResourceId;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "source_component", nullable = false, length = 100)
    private String sourceComponent;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "retention_category", nullable = false, length = 64)
    private String retentionCategory;

    @Column(name = "chain_partition_key", nullable = false, length = 64)
    private String chainPartitionKey;

    @Column(name = "chain_sequence", nullable = false)
    private Long chainSequence;

    @Column(name = "previous_record_hash", nullable = false, length = 64)
    private String previousRecordHash;

    @Column(name = "integrity_hash", nullable = false, length = 64)
    private String integrityHash;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @PrePersist
    public void prePersist() {
        if (eventTimestamp == null) {
            eventTimestamp = Instant.now();
        }
        if (recordedAt == null) {
            recordedAt = Instant.now();
        }
        if (schemaVersion == null) {
            schemaVersion = "1.0.0";
        }
        if (companyScope == null) {
            companyScope = "GLOBAL";
        }
        if (retentionCategory == null) {
            retentionCategory = "GENERAL_AUDIT";
        }
        if (sourceComponent == null) {
            sourceComponent = "HIRRAPP_CORE";
        }
        if (chainPartitionKey == null) {
            chainPartitionKey = "GLOBAL";
        }
    }
}

