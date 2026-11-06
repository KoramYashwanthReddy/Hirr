package com.hyrrapp.modules.resumeintelligence.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ArchitectureDiagnosticDto {
    private String jvmVersion;
    private long jvmHeapUsedMb;
    private long jvmHeapMaxMb;
    private long jvmHeapCommittedMb;
    private long databasePingMs;
    private boolean databaseConnected;
    private List<String> activeProfiles;
    private boolean storageDirectoryWritable;
    private String storageBackend;
    private boolean outboxServiceActive;
    private int canonicalSkillsLoaded;
    private int canonicalSynonymsLoaded;
    private boolean jobMatchingEngineActive;
    private boolean entitlementServiceActive;
    private boolean tikaLibrariesPresent;
    private String securityPosture;
}

