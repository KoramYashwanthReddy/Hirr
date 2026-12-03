package com.hyrrapp.modules.support.inventory.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.inventory.dto.IamInventoryDtos;
import com.hyrrapp.modules.support.inventory.entity.IamInventorySnapshotEntity;
import com.hyrrapp.modules.support.inventory.repository.IamInventorySnapshotRepository;
import com.hyrrapp.modules.support.inventory.service.IamInventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class IamInventoryServiceImpl implements IamInventoryService {
    private static final int MAX_MANIFEST_BYTES = 5 * 1024 * 1024;
    private final IamInventorySnapshotRepository repository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public IamInventoryDtos.SnapshotDetails getCurrent() {
        return repository.findFirstByPublicationStatusOrderByCreatedAtDesc("PUBLISHED")
                .map(this::toDetails).orElseGet(this::emptyDetails);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IamInventoryDtos.SnapshotSummary> getSnapshots() {
        return repository.findTop25ByOrderByCreatedAtDesc().stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public IamInventoryDtos.Comparison compareCurrent() {
        List<IamInventorySnapshotEntity> snapshots = repository.findTop25ByOrderByCreatedAtDesc();
        if (snapshots.isEmpty()) {
            return new IamInventoryDtos.Comparison(null, null, Map.of(), Map.of(), List.of(), "NO_SNAPSHOT");
        }
        IamInventorySnapshotEntity current = snapshots.get(0);
        IamInventorySnapshotEntity previous = snapshots.size() > 1 ? snapshots.get(1) : null;
        Map<String, Integer> currentTotals = readTotals(current.getTotalsJson());
        Map<String, Integer> previousTotals = previous == null ? Map.of() : readTotals(previous.getTotalsJson());
        Set<String> categories = new LinkedHashSet<>();
        categories.addAll(currentTotals.keySet());
        categories.addAll(previousTotals.keySet());
        List<String> changed = categories.stream().filter(key -> !Objects.equals(currentTotals.get(key), previousTotals.get(key))).toList();
        return new IamInventoryDtos.Comparison(current.getSnapshotId(), previous == null ? null : previous.getSnapshotId(),
                currentTotals, previousTotals, changed, previous == null ? "BASELINE" : "COMPARED");
    }

    @Override
    @Transactional
    public IamInventoryDtos.SnapshotDetails ingest(String actor, IamInventoryDtos.ManifestRequest request) {
        Objects.requireNonNull(request, "manifest request is required");
        List<IamInventoryDtos.InventoryItem> items = safe(request.items());
        List<IamInventoryDtos.Traceability> traceability = safe(request.traceability());
        List<IamInventoryDtos.Finding> findings = safe(request.findings());
        if (items.size() > 20_000 || traceability.size() > 20_000 || findings.size() > 5_000) {
            throw new IllegalArgumentException("Inventory manifest exceeds the supported bounded size");
        }
        String manifestJson = write(request);
        if (manifestJson.getBytes(StandardCharsets.UTF_8).length > MAX_MANIFEST_BYTES) {
            throw new IllegalArgumentException("Inventory manifest exceeds the 5 MB limit");
        }
        Instant now = Instant.now();
        Map<String, Integer> totals = items.stream().collect(Collectors.groupingBy(
                item -> safeText(item.category(), "UNKNOWN"), LinkedHashMap::new, Collectors.summingInt(item -> 1)));
        totals.put("traceability", traceability.size());
        totals.put("findings", findings.size());
        String status = "COMPLETE".equalsIgnoreCase(request.discoveryStatus()) ? "PUBLISHED" : "PARTIAL";
        String snapshotId = "iam-inventory-" + UUID.randomUUID();
        String warningsJson = write(safe(request.warnings()));
        IamInventorySnapshotEntity entity = IamInventorySnapshotEntity.builder()
                .snapshotId(snapshotId)
                .baselineId(request.repositoryCommit())
                .applicationId(request.applicationId())
                .owningService(request.owningService())
                .repositoryCommit(request.repositoryCommit())
                .buildId(request.buildId())
                .discoveryStatus(safeText(request.discoveryStatus(), "PARTIAL"))
                .publicationStatus(status)
                .totalsJson(write(totals))
                .manifestJson(manifestJson)
                .warningsJson(warningsJson)
                .integritySha256(sha256(manifestJson))
                .createdAt(now)
                .completedAt(now)
                .createdBy(safeText(actor, "authenticated-operator"))
                .build();
        repository.save(entity);
        return toDetails(entity);
    }

    private IamInventoryDtos.SnapshotDetails toDetails(IamInventorySnapshotEntity entity) {
        try {
            IamInventoryDtos.ManifestRequest request = objectMapper.readValue(entity.getManifestJson(), IamInventoryDtos.ManifestRequest.class);
            return new IamInventoryDtos.SnapshotDetails(toSummary(entity), safe(request.items()), safe(request.traceability()), safe(request.findings()));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored inventory snapshot is not readable", exception);
        }
    }

    private IamInventoryDtos.SnapshotSummary toSummary(IamInventorySnapshotEntity entity) {
        Map<String, Integer> totals = readTotals(entity.getTotalsJson());
        Map<String, String> coverage = new LinkedHashMap<>();
        coverage.put("role-discovery", coverage(totals, "ROLE"));
        coverage.put("permission-discovery", coverage(totals, "PERMISSION"));
        coverage.put("api-discovery", coverage(totals, "API_ENDPOINT"));
        coverage.put("traceability", coverage(totals, "traceability"));
        coverage.put("evidence-freshness", entity.getPublicationStatus().equals("PUBLISHED") ? "CURRENT" : "STALE_OR_PARTIAL");
        return new IamInventoryDtos.SnapshotSummary(entity.getSnapshotId(), entity.getBaselineId(), entity.getApplicationId(),
                entity.getOwningService(), entity.getRepositoryCommit(), entity.getBuildId(), entity.getDiscoveryStatus(),
                entity.getPublicationStatus(), entity.getCreatedAt(), entity.getCompletedAt(), totals, coverage,
                readList(entity.getWarningsJson()), entity.getIntegritySha256());
    }

    private IamInventoryDtos.SnapshotDetails emptyDetails() {
        IamInventoryDtos.SnapshotSummary summary = new IamInventoryDtos.SnapshotSummary(null, null, null, null, null, null,
                "MISSING", "NO_SNAPSHOT", null, null, Map.of(), Map.of(), List.of("No trusted manifest has been ingested"), null);
        return new IamInventoryDtos.SnapshotDetails(summary, List.of(), List.of(), List.of());
    }

    private String coverage(Map<String, Integer> totals, String category) {
        return totals.getOrDefault(category, 0) > 0 ? "EVIDENCE_PRESENT" : "MISSING_OR_UNVERIFIED";
    }

    private Map<String, Integer> readTotals(String value) { try { return objectMapper.readValue(value, new TypeReference<>() {}); } catch (Exception e) { return Map.of(); } }
    private List<String> readList(String value) { try { return objectMapper.readValue(value, new TypeReference<>() {}); } catch (Exception e) { return List.of("Stored warning metadata unreadable"); } }
    private String write(Object value) { try { return objectMapper.writeValueAsString(value); } catch (JsonProcessingException e) { throw new IllegalArgumentException("Manifest serialization failed", e); } }
    private String sha256(String value) { try { byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)); StringBuilder result = new StringBuilder(); for (byte b : digest) result.append(String.format("%02x", b)); return result.toString(); } catch (NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 unavailable", e); } }
    private String safeText(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }
    private <T> List<T> safe(List<T> values) { return values == null ? List.of() : List.copyOf(values); }
}
