package com.hyrrapp.modules.support.inventory.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Entity
@Table(name = "iam_inventory_snapshots")
public class IamInventorySnapshotEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "snapshot_id", nullable = false, unique = true, length = 64)
    private String snapshotId;
    @Column(name = "baseline_id", length = 160) private String baselineId;
    @Column(name = "application_id", nullable = false, length = 160) private String applicationId;
    @Column(name = "owning_service", length = 160) private String owningService;
    @Column(name = "repository_commit", length = 160) private String repositoryCommit;
    @Column(name = "build_id", length = 160) private String buildId;
    @Column(name = "discovery_status", nullable = false, length = 32) private String discoveryStatus;
    @Column(name = "publication_status", nullable = false, length = 32) private String publicationStatus;
    @Column(name = "totals_json", nullable = false, columnDefinition = "TEXT") private String totalsJson;
    @Column(name = "manifest_json", nullable = false, columnDefinition = "TEXT") private String manifestJson;
    @Column(name = "warnings_json", nullable = false, columnDefinition = "TEXT") private String warningsJson;
    @Column(name = "integrity_sha256", nullable = false, length = 64) private String integritySha256;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "created_by", nullable = false, length = 160) private String createdBy;
}
