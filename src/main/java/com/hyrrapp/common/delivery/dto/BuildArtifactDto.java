package com.hyrrapp.common.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BuildArtifactDto {
    private String artifactId;
    private String versionTag;
    private String commitSha;
    private String branch;
    private String artifactPath;
    private Long artifactSizeBytes;
    private String checksumSha256;
    private String sbomDigest;
    private String status;
    private String createdAt;
}

