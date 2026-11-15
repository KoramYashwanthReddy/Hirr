package com.hyrrapp.common.supplychain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_dependency_inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DependencyInventoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "component_purl", length = 255, nullable = false, unique = true)
    private String componentPurl;

    @Column(name = "ecosystem", length = 40, nullable = false)
    private String ecosystem; // MAVEN, NPM

    @Column(name = "group_id", length = 150)
    private String groupId;

    @Column(name = "artifact_id", length = 150, nullable = false)
    private String artifactId;

    @Column(name = "version", length = 80, nullable = false)
    private String version;

    @Column(name = "scope", length = 40, nullable = false)
    @Builder.Default
    private String scope = "compile"; // compile, runtime, provided, test, dev

    @Column(name = "is_direct", nullable = false)
    @Builder.Default
    private Boolean isDirect = true;

    @Column(name = "license", length = 100)
    @Builder.Default
    private String license = "Apache-2.0";

    @Column(name = "sha256_checksum", length = 64)
    private String sha256Checksum;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    public void onPreUpdate() {
        this.updatedAt = Instant.now();
    }
}

