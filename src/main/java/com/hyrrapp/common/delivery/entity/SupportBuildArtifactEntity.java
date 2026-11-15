package com.hyrrapp.common.delivery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_build_artifacts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportBuildArtifactEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "artifact_id", nullable = false, unique = true, length = 64)
    private String artifactId;

    @Column(name = "version_tag", nullable = false, length = 64)
    private String versionTag;

    @Column(name = "commit_sha", nullable = false, length = 64)
    private String commitSha;

    @Column(name = "branch", nullable = false, length = 128)
    private String branch;

    @Column(name = "artifact_path", nullable = false, length = 500)
    private String artifactPath;

    @Column(name = "artifact_size_bytes", nullable = false)
    private Long artifactSizeBytes;

    @Column(name = "checksum_sha256", nullable = false, length = 64)
    private String checksumSha256;

    @Column(name = "sbom_digest", length = 64)
    private String sbomDigest;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (branch == null) branch = "main";
        if (status == null) status = "VALIDATED";
    }
}

