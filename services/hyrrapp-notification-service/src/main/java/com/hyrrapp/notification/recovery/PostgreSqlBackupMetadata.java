package com.hyrrapp.notification.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * Module 38: Metadata record associated with a PostgreSQL database backup.
 * Stored in backup manifest.json and validated before restoration.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostgreSqlBackupMetadata {
    private String backupId;
    private String databaseName;
    private int port;
    private String host;
    private Instant createdAt;
    private String schemaVersion;
    private String checksumSha256;
    private long dumpSizeBytes;
    private Map<String, Long> tableCounts;
    private String status;
}

