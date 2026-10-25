package com.hyrrapp.common.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupManifest {
    private String backupId;
    private String environment;
    private Instant createdAt;
    private String gitCommit;
    private String schemaVersion;
    @Builder.Default
    private List<BackupArtifact> artifacts = new ArrayList<>();
    @Builder.Default
    private Map<String, String> metadata = new HashMap<>();
    private String manifestSha256;
}
