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
@Table(name = "support_migration_definitions")
public class SupportMigrationDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "migration_id", nullable = false, unique = true, length = 64)
    private String migrationId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "source_type", nullable = false, length = 64)
    private String sourceType; // JSON_STREAM, CSV_STREAM, POSTGRES_STAGING_TABLE, EXTERNAL_REST_FIXTURE

    @Column(name = "source_identifier", nullable = false, length = 255)
    private String sourceIdentifier;

    @Column(name = "target_domain", nullable = false, length = 64)
    private String targetDomain; // SUPPORT_TICKETS, COMPANY_ONBOARDING, USER_IDENTITIES, BILLING_RECORDS

    @Column(name = "mapping_version", nullable = false, length = 32)
    private String mappingVersion;

    @Column(name = "transformation_version", nullable = false, length = 32)
    private String transformationVersion;

    @Column(name = "batch_size", nullable = false)
    private Integer batchSize;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // DRAFT, READY, RUNNING, PAUSED, COMPLETED, COMPLETED_WITH_ERRORS, FAILED, CANCELLED

    @Column(name = "total_records_expected", nullable = false)
    private Integer totalRecordsExpected;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (status == null) status = "READY";
        if (mappingVersion == null) mappingVersion = "1.0.0";
        if (transformationVersion == null) transformationVersion = "1.0.0";
        if (batchSize == null) batchSize = 100;
        if (totalRecordsExpected == null) totalRecordsExpected = 0;
        if (createdBy == null) createdBy = "lead-architect";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

