package com.hyrrapp.modules.support.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IamInventoryDtos {
    private IamInventoryDtos() { }

    public record InventoryItem(
            @NotBlank @Size(max = 160) String inventoryId,
            @NotBlank @Size(max = 64) String category,
            @Size(max = 240) String nativeIdentifier,
            @Size(max = 160) String authority,
            @Size(max = 240) String owner,
            @Size(max = 512) String source,
            @Size(max = 120) String scope,
            @Size(max = 64) String status,
            @Size(max = 32) String confidence,
            @Size(max = 1000) String evidence,
            @Size(max = 120) String roadmapModule) { }

    public record Traceability(
            @NotBlank @Size(max = 160) String traceId,
            @Size(max = 160) String roleId,
            @Size(max = 160) String permissionId,
            @Size(max = 160) String endpointId,
            @Size(max = 240) String frontendRoute,
            @Size(max = 1000) String enforcement,
            @Size(max = 64) String status) { }

    public record Finding(
            @NotBlank @Size(max = 160) String findingId,
            @Size(max = 8) String severity,
            @NotBlank @Size(max = 120) String code,
            @Size(max = 160) String subjectId,
            @Size(max = 64) String category,
            @Size(max = 64) String status,
            @Size(max = 32) String confidence,
            @Size(max = 1000) String evidence,
            @Size(max = 120) String roadmapModule) { }

    public record ManifestRequest(
            @NotBlank @Size(max = 80) String schemaVersion,
            @NotBlank @Size(max = 160) String applicationId,
            @Size(max = 160) String owningService,
            @Size(max = 160) String buildId,
            @Size(max = 160) String repositoryCommit,
            @Size(max = 80) String discoveryToolVersion,
            @Size(max = 80) String runtimeProfile,
            @Size(max = 32) String discoveryStatus,
            @Valid @Size(max = 20000) List<InventoryItem> items,
            @Valid @Size(max = 20000) List<Traceability> traceability,
            @Valid @Size(max = 5000) List<Finding> findings,
            @Size(max = 200) List<String> warnings) { }

    public record SnapshotSummary(
            String snapshotId,
            String baselineId,
            String applicationId,
            String owningService,
            String repositoryCommit,
            String buildId,
            String discoveryStatus,
            String publicationStatus,
            Instant createdAt,
            Instant completedAt,
            Map<String, Integer> totals,
            Map<String, String> coverage,
            List<String> warnings,
            String integritySha256) { }

    public record SnapshotDetails(
            SnapshotSummary summary,
            List<InventoryItem> items,
            List<Traceability> traceability,
            List<Finding> findings) { }

    public record Comparison(
            String currentSnapshotId,
            String previousSnapshotId,
            Map<String, Integer> currentTotals,
            Map<String, Integer> previousTotals,
            List<String> changedCategories,
            String status) { }
}
