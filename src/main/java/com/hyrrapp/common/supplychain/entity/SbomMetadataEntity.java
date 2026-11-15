package com.hyrrapp.common.supplychain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_sbom_metadata")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SbomMetadataEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sbom_id", length = 80, nullable = false, unique = true)
    private String sbomId;

    @Column(name = "spec_version", length = 20, nullable = false)
    @Builder.Default
    private String specVersion = "1.6";

    @Column(name = "format", length = 20, nullable = false)
    @Builder.Default
    private String format = "CycloneDX";

    @Column(name = "serial_number", length = 120, nullable = false)
    private String serialNumber;

    @Column(name = "component_count", nullable = false)
    @Builder.Default
    private Integer componentCount = 0;

    @Column(name = "artifact_sha256", length = 64)
    private String artifactSha256;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @PrePersist
    public void onPrePersist() {
        if (generatedAt == null) generatedAt = Instant.now();
    }
}

