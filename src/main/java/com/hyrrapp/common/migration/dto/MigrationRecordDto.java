package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationRecordDto {
    private String mappingId;
    private String migrationId;
    private String sourceRecordId;
    private String targetRecordId;
    private String targetDomain;
    private String tenantId;
    private String status;
    private String payloadHash;
    private String errorMessage;
    private OffsetDateTime migratedAt;
}

