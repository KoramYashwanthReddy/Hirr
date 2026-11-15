package com.hyrrapp.common.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterArtifactRequest {

    @NotBlank(message = "artifactId is required")
    private String artifactId;

    @NotBlank(message = "versionTag is required")
    private String versionTag;

    @NotBlank(message = "commitSha is required")
    private String commitSha;

    private String branch;

    @NotBlank(message = "artifactPath is required")
    private String artifactPath;

    @NotNull(message = "artifactSizeBytes is required")
    @Positive
    private Long artifactSizeBytes;

    @NotBlank(message = "checksumSha256 is required")
    private String checksumSha256;

    private String sbomDigest;
}

