package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityBackupInventoryDto {
    private Long id;
    private String inventoryId;
    private String componentName;
    private String backupScope;
    private String storageLocation;
    private String frequencyCron;
    private Integer retentionDays;
    private String encryptionType;
    private String verificationLevel;
    private Instant lastBackupAt;
    private String lastBackupStatus;
    private Long lastBackupSizeBytes;
    private String lastChecksumSha256;
    private Instant createdAt;
}
