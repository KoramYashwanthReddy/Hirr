package com.hyrrapp.common.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupArtifact {
    private String fileName;
    private BackupComponentType component;
    private BackupStrategy strategy;
    private long sizeBytes;
    private String sha256Checksum;
    @Builder.Default
    private EncryptionStatus encryption = EncryptionStatus.UNENCRYPTED;
    private Instant createdAt;
}
