package com.hyrrapp.common.migration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_migration_records")
public class SupportMigrationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mapping_id", nullable = false, unique = true, length = 64)
    private String mappingId;

    @Column(name = "migration_id", nullable = false, length = 64)
    private String migrationId;

    @Column(name = "source_record_id", nullable = false, length = 128)
    private String sourceRecordId;

    @Column(name = "target_record_id", length = 128)
    private String targetRecordId;

    @Column(name = "target_domain", nullable = false, length = 64)
    private String targetDomain;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // MIGRATED, QUARANTINED, SKIPPED, DUPLICATE

    @Column(name = "payload_hash", nullable = false, length = 128)
    private String payloadHash;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "migrated_at", nullable = false)
    private OffsetDateTime migratedAt;

    @PrePersist
    public void prePersist() {
        if (migratedAt == null) migratedAt = OffsetDateTime.now();
        if (status == null) status = "MIGRATED";
        if (tenantId == null) tenantId = "tenant-default";
    }
}

