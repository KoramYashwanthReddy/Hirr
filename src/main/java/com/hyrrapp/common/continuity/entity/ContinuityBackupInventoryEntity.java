package com.hyrrapp.common.continuity.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_continuity_backup_inventories")
public class ContinuityBackupInventoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inventory_id", nullable = false, unique = true, length = 64)
    private String inventoryId;

    @Column(name = "component_name", nullable = false, length = 128)
    private String componentName;

    @Column(name = "backup_scope", nullable = false, length = 64)
    private String backupScope; // DATABASE_LOGICAL, LOCAL_FILES, APPLICATION_CONFIG, AUDIT_TRAIL

    @Column(name = "storage_location", nullable = false, length = 255)
    private String storageLocation;

    @Column(name = "frequency_cron", nullable = false, length = 64)
    private String frequencyCron;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 30;

    @Column(name = "encryption_type", nullable = false, length = 64)
    @Builder.Default
    private String encryptionType = "AES-256-GCM";

    @Column(name = "verification_level", nullable = false, length = 64)
    @Builder.Default
    private String verificationLevel = "SHA256_HEADER_INTEGRITY";

    @Column(name = "last_backup_at")
    private Instant lastBackupAt;

    @Column(name = "last_backup_status", nullable = false, length = 32)
    @Builder.Default
    private String lastBackupStatus = "HEALTHY"; // HEALTHY, FAILED, DEGRADED, UNVERIFIED

    @Column(name = "last_backup_size_bytes", nullable = false)
    @Builder.Default
    private Long lastBackupSizeBytes = 0L;

    @Column(name = "last_checksum_sha256", length = 64)
    private String lastChecksumSha256;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
