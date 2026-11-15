package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseDefinitionDto {
    private Long id;
    private String releaseId;
    private String version;
    private String commitSha;
    private String buildArtifactDigest;
    private String targetEnvironment;
    private String deploymentStrategy;
    private String changeSummary;
    private String status;
    private String healthStatus;
    private boolean automatedTestsPassed;
    private boolean contractCompatible;
    private boolean dbMigrationCompatible;
    private boolean rollbackEligible;
    private String previousReleaseId;
    private String approvedBy;
    private String twoPersonApprover;
    private OffsetDateTime createdAt;
    private OffsetDateTime deployedAt;
    private OffsetDateTime approvedAt;
}

