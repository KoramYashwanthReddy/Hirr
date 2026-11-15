package com.hyrrapp.common.release.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReleaseRequest {

    @NotBlank(message = "Version is required")
    private String version;

    @NotBlank(message = "Commit SHA is required")
    private String commitSha;

    @NotBlank(message = "Build artifact digest is required")
    private String buildArtifactDigest;

    @NotBlank(message = "Target environment is required")
    private String targetEnvironment;

    private String deploymentStrategy;

    @NotBlank(message = "Change summary is required")
    private String changeSummary;

    private String previousReleaseId;

    private Boolean automatedTestsPassed;

    private Boolean contractCompatible;

    private Boolean dbMigrationCompatible;
}

