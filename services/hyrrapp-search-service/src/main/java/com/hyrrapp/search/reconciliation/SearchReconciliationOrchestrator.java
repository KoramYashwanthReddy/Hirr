package com.hyrrapp.search.reconciliation;

import com.fasterxml.jackson.databind.JsonNode;
import com.hyrrapp.search.backfill.HistoricalDataExtractor;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch.core.GetResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Enterprise orchestrator for source-to-index reconciliation, discrepancy detection,
 * dry-run auditing, and safe idempotent repair.
 */
@Slf4j
@Service
public class SearchReconciliationOrchestrator {

    private final Map<IndexFamily, HistoricalDataExtractor<?>> extractors;
    private final ReconciliationCheckpointRepository checkpointRepository;
    private final CanonicalIndexRegistry indexRegistry;
    private final OpenSearchProperties openSearchProperties;
    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final ReconciliationMetrics metrics;

    public SearchReconciliationOrchestrator(
            List<HistoricalDataExtractor<?>> extractorList,
            ReconciliationCheckpointRepository checkpointRepository,
            CanonicalIndexRegistry indexRegistry,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> clientProvider,
            ReconciliationMetrics metrics) {
        this.extractors = extractorList.stream()
                .collect(Collectors.toMap(HistoricalDataExtractor::getSupportedFamily, Function.identity()));
        this.checkpointRepository = checkpointRepository;
        this.indexRegistry = indexRegistry;
        this.openSearchProperties = openSearchProperties;
        this.clientProvider = clientProvider;
        this.metrics = metrics;
    }

    /**
     * Executes reconciliation across specified or all managed index families.
     */
    public ReconciliationExecutionReport runReconciliation(ReconciliationBatchRequest request) {
        if (request == null) {
            request = ReconciliationBatchRequest.builder().build();
        }

        String runId = (request.getRunId() != null && !request.getRunId().isBlank())
                ? request.getRunId().trim()
                : UUID.randomUUID().toString();
        request.setRunId(runId);

        boolean dryRun = request.isDryRun();
        log.info("Starting HUSP Search Reconciliation [runId={}, dryRun={}, domain={}, tenantId={}]",
                runId, dryRun, request.getDomain() != null ? request.getDomain() : "ALL", request.getTenantId());

        long startNanos = System.nanoTime();
        LocalDateTime startedAt = LocalDateTime.now();

        List<IndexFamily> targetFamilies;
        if (request.getDomain() != null) {
            targetFamilies = Collections.singletonList(request.getDomain());
        } else {
            targetFamilies = Arrays.asList(IndexFamily.values());
        }

        Map<String, DomainReconciliationReport> domainReports = new LinkedHashMap<>();
        long totalScanned = 0;
        long totalDiscrepancies = 0;
        long totalRepaired = 0;
        long totalSkipped = 0;
        long totalFailed = 0;
        boolean hasErrors = false;

        for (IndexFamily family : targetFamilies) {
            try {
                DomainReconciliationReport report = reconcileDomain(family, request);
                domainReports.put(family.name(), report);

                totalScanned += report.getScannedCount();
                totalDiscrepancies += (report.getMissingCount() + report.getStaleCount() +
                        report.getOrphanedCount() + report.getIneligibleCount());
                totalRepaired += report.getRepairedCount();
                totalSkipped += report.getSkippedCount();
                totalFailed += report.getFailedCount();

                if (report.getStatus() == ReconciliationRunState.FAILED ||
                        report.getStatus() == ReconciliationRunState.COMPLETED_WITH_ERRORS) {
                    hasErrors = true;
                }
            } catch (Exception ex) {
                log.error("Fatal failure reconciling domain {}: {}", family, ex.getMessage(), ex);
                hasErrors = true;
                domainReports.put(family.name(), DomainReconciliationReport.builder()
                        .domain(family)
                        .status(ReconciliationRunState.FAILED)
                        .dryRun(dryRun)
                        .errorMessage(ex.getMessage())
                        .build());
            }
        }

        LocalDateTime completedAt = LocalDateTime.now();
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;

        ReconciliationRunState overallStatus = hasErrors
                ? (totalRepaired > 0 || totalScanned > 0 ? ReconciliationRunState.COMPLETED_WITH_ERRORS : ReconciliationRunState.FAILED)
                : ReconciliationRunState.COMPLETED;

        metrics.recordDuration("all", System.nanoTime() - startNanos);

        return ReconciliationExecutionReport.builder()
                .runId(runId)
                .dryRun(dryRun)
                .overallStatus(overallStatus)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .totalScanned(totalScanned)
                .totalDiscrepancies(totalDiscrepancies)
                .totalRepaired(totalRepaired)
                .totalSkipped(totalSkipped)
                .totalFailed(totalFailed)
                .durationMs(durationMs)
                .domainReports(domainReports)
                .build();
    }

    /**
     * Bounded reconciliation for a single domain family.
     */
    public DomainReconciliationReport reconcileDomain(IndexFamily family, ReconciliationBatchRequest request) {
        HistoricalDataExtractor<?> extractor = extractors.get(family);
        if (extractor == null) {
            throw new IllegalArgumentException("No registered historical extractor for domain " + family);
        }

        String runId = request.getRunId();
        boolean dryRun = request.isDryRun();
        int batchSize = request.getEffectiveBatchSize();
        Long maxRecords = request.getMaxRecords();

        ReconciliationCheckpoint checkpoint = getOrCreateCheckpoint(runId, family, dryRun);
        checkpoint.setStatus(ReconciliationRunState.RUNNING);
        checkpoint.setStartedAt(LocalDateTime.now());
        saveCheckpoint(checkpoint);

        metrics.recordRunStarted(family.name(), dryRun);

        String targetWriteAlias = family.getWriteAlias();
        Long lastId = checkpoint.getLastProcessedId();
        long scanned = checkpoint.getScannedCount();
        long missing = checkpoint.getMissingCount();
        long stale = checkpoint.getStaleCount();
        long orphaned = checkpoint.getOrphanedCount();
        long ineligible = checkpoint.getIneligibleCount();
        long repaired = checkpoint.getRepairedCount();
        long skipped = checkpoint.getSkippedCount();
        long failed = checkpoint.getFailedCount();

        List<DiscrepancyItem> discrepancyItems = new ArrayList<>();
        boolean domainHasErrors = false;
        String errorMessage = null;

        try {
            while (true) {
                if (maxRecords != null && scanned >= maxRecords) {
                    log.info("Reached maximum record scan limit ({}) for domain {}", maxRecords, family);
                    break;
                }

                int effectiveBatch = (maxRecords != null)
                        ? (int) Math.min(batchSize, maxRecords - scanned)
                        : batchSize;

                List<?> batch = extractor.extractBatch(lastId, effectiveBatch);
                if (batch == null || batch.isEmpty()) {
                    break; // Exhausted table
                }

                for (Object record : batch) {
                    Long recordId = invokeExtractId(extractor, record);
                    lastId = recordId;
                    scanned++;

                    try {
                        DiscrepancyItem item = inspectAndReconcileItem(
                                family, extractor, record, recordId, targetWriteAlias, dryRun, request.getTenantId()
                        );

                        if (item != null) {
                            discrepancyItems.add(item);
                            metrics.recordDiscrepancy(family.name(), item.getDiscrepancyType());

                            switch (item.getDiscrepancyType()) {
                                case MISSING_DOCUMENT -> missing++;
                                case STALE_DOCUMENT -> stale++;
                                case INELIGIBLE_DOCUMENT -> ineligible++;
                                case ORPHANED_DOCUMENT -> orphaned++;
                                case CONFLICT_STATE -> failed++;
                            }

                            if (item.isRepaired()) {
                                repaired++;
                                metrics.recordRepair(family.name(), item.getIntendedAction());
                            }
                        } else {
                            skipped++;
                        }
                    } catch (Exception ex) {
                        failed++;
                        domainHasErrors = true;
                        log.warn("Error reconciling record {} in domain {}: {}", recordId, family, ex.getMessage());
                    }
                }

                // Update checkpoint after batch
                checkpoint.setLastProcessedId(lastId);
                checkpoint.setScannedCount(scanned);
                checkpoint.setMissingCount(missing);
                checkpoint.setStaleCount(stale);
                checkpoint.setOrphanedCount(orphaned);
                checkpoint.setIneligibleCount(ineligible);
                checkpoint.setRepairedCount(repaired);
                checkpoint.setSkippedCount(skipped);
                checkpoint.setFailedCount(failed);
                saveCheckpoint(checkpoint);
            }

            ReconciliationRunState finalState = domainHasErrors
                    ? ReconciliationRunState.COMPLETED_WITH_ERRORS
                    : ReconciliationRunState.COMPLETED;

            checkpoint.setStatus(finalState);
            checkpoint.setCompletedAt(LocalDateTime.now());
            saveCheckpoint(checkpoint);

            metrics.recordRunCompleted(family.name(), finalState.name());

            return DomainReconciliationReport.builder()
                    .domain(family)
                    .status(finalState)
                    .dryRun(dryRun)
                    .scannedCount(scanned)
                    .missingCount(missing)
                    .staleCount(stale)
                    .orphanedCount(orphaned)
                    .ineligibleCount(ineligible)
                    .repairedCount(repaired)
                    .skippedCount(skipped)
                    .failedCount(failed)
                    .startedAt(checkpoint.getStartedAt())
                    .completedAt(checkpoint.getCompletedAt())
                    .discrepancyItems(discrepancyItems)
                    .errorMessage(errorMessage)
                    .build();

        } catch (Exception e) {
            log.error("Fatal error during reconciliation loop for domain {}: {}", family, e.getMessage(), e);
            checkpoint.setStatus(ReconciliationRunState.FAILED);
            checkpoint.setErrorMessage(e.getMessage());
            checkpoint.setCompletedAt(LocalDateTime.now());
            saveCheckpoint(checkpoint);

            metrics.recordRunCompleted(family.name(), ReconciliationRunState.FAILED.name());

            return DomainReconciliationReport.builder()
                    .domain(family)
                    .status(ReconciliationRunState.FAILED)
                    .dryRun(dryRun)
                    .scannedCount(scanned)
                    .missingCount(missing)
                    .staleCount(stale)
                    .orphanedCount(orphaned)
                    .ineligibleCount(ineligible)
                    .repairedCount(repaired)
                    .skippedCount(skipped)
                    .failedCount(failed)
                    .startedAt(checkpoint.getStartedAt())
                    .completedAt(checkpoint.getCompletedAt())
                    .discrepancyItems(discrepancyItems)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }

    private DiscrepancyItem inspectAndReconcileItem(
            IndexFamily family,
            HistoricalDataExtractor<?> extractor,
            Object record,
            Long recordId,
            String targetIndex,
            boolean dryRun,
            Long tenantScope) {

        SearchEntityType entityType = resolveEntityType(family);
        String docId = SearchDocumentId.of(entityType, recordId).getValue();

        boolean eligible = invokeIsEligible(extractor, record);

        // Retrieve current OpenSearch state
        OpenSearchClient client = clientProvider.getIfAvailable();
        boolean documentExists = false;
        long indexedVersion = -1L;

        if (client != null && openSearchProperties.isEnabled()) {
            try {
                GetResponse<JsonNode> response = client.get(
                        g -> g.index(targetIndex).id(docId),
                        JsonNode.class
                );
                if (response.found()) {
                    documentExists = true;
                    JsonNode docNode = response.source();
                    if (docNode != null && docNode.has("attributes") && docNode.get("attributes").has("version")) {
                        indexedVersion = docNode.get("attributes").get("version").asLong(-1L);
                    }
                }
            } catch (OpenSearchException e) {
                if (e.status() != 404) {
                    throw new RuntimeException("OpenSearch query error for " + docId + ": " + e.getMessage(), e);
                }
            } catch (Exception e) {
                throw new RuntimeException("OpenSearch transport error for " + docId + ": " + e.getMessage(), e);
            }
        }

        // Case 1: Document Absent in OpenSearch
        if (!documentExists) {
            if (eligible) {
                // MISSING_DOCUMENT discrepancy!
                boolean repaired = false;
                if (!dryRun) {
                    SearchDocumentEnvelope envelope = invokeMapToDocument(extractor, record);
                    executeIndex(client, targetIndex, envelope);
                    repaired = true;
                }
                return DiscrepancyItem.builder()
                        .docId(docId)
                        .entityType(entityType)
                        .sourceId(recordId)
                        .discrepancyType(DiscrepancyType.MISSING_DOCUMENT)
                        .intendedAction(ReconciliationAction.INDEX_MISSING)
                        .details("Source record is eligible but derived document was missing from OpenSearch")
                        .repaired(repaired)
                        .build();
            } else {
                return null; // Correctly absent
            }
        }

        // Case 2: Document Exists in OpenSearch
        if (!eligible) {
            // INELIGIBLE_DOCUMENT discrepancy!
            boolean repaired = false;
            if (!dryRun) {
                executeDelete(client, targetIndex, docId);
                repaired = true;
            }
            return DiscrepancyItem.builder()
                    .docId(docId)
                    .entityType(entityType)
                    .sourceId(recordId)
                    .discrepancyType(DiscrepancyType.INELIGIBLE_DOCUMENT)
                    .intendedAction(ReconciliationAction.DELETE_INELIGIBLE)
                    .details("Document is present in index but source record is now ineligible (e.g. ARCHIVED/DRAFT)")
                    .repaired(repaired)
                    .build();
        }

        return null; // Up-to-date and eligible
    }

    private void executeIndex(OpenSearchClient client, String targetIndex, SearchDocumentEnvelope doc) {
        if (client == null || !openSearchProperties.isEnabled()) {
            log.debug("[SIMULATION] Index repair for docId={}", doc.getId());
            return;
        }
        try {
            client.index(idx -> idx
                    .index(targetIndex)
                    .id(doc.getId())
                    .document(doc)
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to apply repair index write: " + e.getMessage(), e);
        }
    }

    private void executeDelete(OpenSearchClient client, String targetIndex, String docId) {
        if (client == null || !openSearchProperties.isEnabled()) {
            log.debug("[SIMULATION] Delete repair for docId={}", docId);
            return;
        }
        try {
            client.delete(d -> d.index(targetIndex).id(docId));
        } catch (OpenSearchException e) {
            if (e.status() != 404) {
                throw new RuntimeException("Failed to apply repair delete: " + e.getMessage(), e);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to apply repair delete: " + e.getMessage(), e);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ReconciliationCheckpoint getOrCreateCheckpoint(String runId, IndexFamily domain, boolean dryRun) {
        return checkpointRepository.findByRunIdAndDomain(runId, domain)
                .orElseGet(() -> ReconciliationCheckpoint.builder()
                        .runId(runId)
                        .domain(domain)
                        .lastProcessedId(0L)
                        .status(ReconciliationRunState.NOT_STARTED)
                        .dryRun(dryRun)
                        .startedAt(LocalDateTime.now())
                        .build());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveCheckpoint(ReconciliationCheckpoint checkpoint) {
        checkpointRepository.save(checkpoint);
    }

    @SuppressWarnings("unchecked")
    private <T> Long invokeExtractId(HistoricalDataExtractor<T> extractor, Object record) {
        return extractor.extractId((T) record);
    }

    @SuppressWarnings("unchecked")
    private <T> boolean invokeIsEligible(HistoricalDataExtractor<T> extractor, Object record) {
        return extractor.isEligible((T) record);
    }

    @SuppressWarnings("unchecked")
    private <T> SearchDocumentEnvelope invokeMapToDocument(HistoricalDataExtractor<T> extractor, Object record) {
        return extractor.mapToDocument((T) record);
    }

    private SearchEntityType resolveEntityType(IndexFamily family) {
        return switch (family) {
            case JOB -> SearchEntityType.JOB;
            case CANDIDATE -> SearchEntityType.CANDIDATE;
            case COMPANY -> SearchEntityType.COMPANY;
            case DOCUMENT -> SearchEntityType.DOCUMENT;
        };
    }
}

