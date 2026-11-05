package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.privacy.SearchDataDeletionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Enterprise orchestrator for historical data backfill into OpenSearch.
 * Coordinates bounded keyset extraction, eligibility screening, canonical mapping,
 * bulk indexing, checkpoint persistence, and restartability across all managed domains.
 */
@Slf4j
@Service
public class SearchBackfillOrchestrator {

    private final Map<IndexFamily, HistoricalDataExtractor<?>> extractors;
    private final HistoricalBatchIndexer batchIndexer;
    private final BackfillCheckpointRepository checkpointRepository;
    private final ObjectProvider<SearchDataDeletionService> deletionServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public SearchBackfillOrchestrator(List<HistoricalDataExtractor<?>> extractorList,
                                      HistoricalBatchIndexer batchIndexer,
                                      BackfillCheckpointRepository checkpointRepository,
                                      ObjectProvider<SearchDataDeletionService> deletionServiceProvider) {
        this.extractors = extractorList.stream()
                .collect(Collectors.toMap(HistoricalDataExtractor::getSupportedFamily, Function.identity()));
        this.batchIndexer = batchIndexer;
        this.checkpointRepository = checkpointRepository;
        this.deletionServiceProvider = deletionServiceProvider;
    }

    public SearchBackfillOrchestrator(List<HistoricalDataExtractor<?>> extractorList,
                                      HistoricalBatchIndexer batchIndexer,
                                      BackfillCheckpointRepository checkpointRepository) {
        this(extractorList, batchIndexer, checkpointRepository, null);
    }

    /**
     * Executes backfill according to the provided request parameters.
     */
    public BackfillExecutionReport runBackfill(BackfillBatchRequest request) {
        if (request == null) {
            request = BackfillBatchRequest.builder().build();
        }

        String runId = (request.getRunId() != null && !request.getRunId().isBlank())
                ? request.getRunId().trim()
                : UUID.randomUUID().toString();
        request.setRunId(runId);

        boolean dryRun = request.isDryRun();
        int batchSize = request.getEffectiveBatchSize();
        Long maxRecords = request.getMaxRecords();

        log.info("Starting historical search backfill [runId: {}, dryRun: {}, batchSize: {}, targetDomain: {}]",
                runId, dryRun, batchSize, request.getDomain() != null ? request.getDomain() : "ALL");

        long startNanos = System.nanoTime();
        LocalDateTime startedAt = LocalDateTime.now();

        List<IndexFamily> domainsToProcess = resolveTargetDomains(request.getDomain());
        BackfillExecutionReport overallReport = BackfillExecutionReport.builder()
                .runId(runId)
                .dryRun(dryRun)
                .startedAt(startedAt)
                .build();

        for (IndexFamily family : domainsToProcess) {
            DomainBackfillReport domainReport = processDomain(family, request, runId);
            overallReport.addDomainReport(family, domainReport);
        }

        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        overallReport.setCompletedAt(LocalDateTime.now());
        overallReport.setDurationMs(durationMs);
        overallReport.recomputeTotals();

        log.info("Finished historical search backfill [runId: {}, status: {}, duration: {}ms, discovered: {}, eligible: {}, indexed: {}, skipped: {}, failed: {}]",
                runId, overallReport.getStatus(), durationMs,
                overallReport.getTotalDiscovered(), overallReport.getTotalEligible(),
                overallReport.getTotalIndexed(), overallReport.getTotalSkipped(), overallReport.getTotalFailed());

        return overallReport;
    }

    /**
     * Resumes an existing or interrupted backfill run from its last saved checkpoints.
     */
    public BackfillExecutionReport resumeBackfill(String runId) {
        if (runId == null || runId.isBlank()) {
            throw new IllegalArgumentException("Run ID must not be null or blank to resume");
        }

        List<BackfillCheckpoint> checkpoints = checkpointRepository.findByRunId(runId);
        if (checkpoints.isEmpty()) {
            throw new IllegalArgumentException("No existing checkpoints found for run ID: " + runId);
        }

        log.info("Resuming historical backfill run {} across {} tracked domains", runId, checkpoints.size());

        BackfillExecutionReport report = BackfillExecutionReport.builder()
                .runId(runId)
                .dryRun(false)
                .startedAt(LocalDateTime.now())
                .build();

        long startNanos = System.nanoTime();

        for (BackfillCheckpoint checkpoint : checkpoints) {
            if (checkpoint.getStatus() == BackfillRunStatus.COMPLETED) {
                log.info("Domain {} already COMPLETED in run {}. Skipping resumption.", checkpoint.getDomain(), runId);
                DomainBackfillReport domainReport = DomainBackfillReport.builder()
                        .domain(checkpoint.getDomain())
                        .status(BackfillRunStatus.COMPLETED)
                        .lastProcessedId(checkpoint.getLastProcessedId())
                        .discoveredCount(checkpoint.getDiscoveredCount())
                        .eligibleCount(checkpoint.getEligibleCount())
                        .indexedCount(checkpoint.getIndexedCount())
                        .skippedCount(checkpoint.getSkippedCount())
                        .failedCount(checkpoint.getFailedCount())
                        .dryRun(checkpoint.isDryRun())
                        .build();
                report.addDomainReport(checkpoint.getDomain(), domainReport);
                continue;
            }

            BackfillBatchRequest resumeRequest = BackfillBatchRequest.builder()
                    .runId(runId)
                    .domain(checkpoint.getDomain())
                    .batchSize(100)
                    .startFromId(checkpoint.getLastProcessedId())
                    .dryRun(checkpoint.isDryRun())
                    .build();

            DomainBackfillReport domainReport = processDomain(checkpoint.getDomain(), resumeRequest, runId);
            report.addDomainReport(checkpoint.getDomain(), domainReport);
        }

        report.setCompletedAt(LocalDateTime.now());
        report.setDurationMs((System.nanoTime() - startNanos) / 1_000_000);
        report.recomputeTotals();

        return report;
    }

    /**
     * Dry run evaluation of backfill. Validates selection, eligibility, and canonical mapping
     * without mutating indices or persisting checkpoints.
     */
    public BackfillExecutionReport dryRun(BackfillBatchRequest request) {
        if (request == null) {
            request = BackfillBatchRequest.builder().build();
        }
        request.setDryRun(true);
        return runBackfill(request);
    }

    @SuppressWarnings("unchecked")
    private <T> DomainBackfillReport processDomain(IndexFamily family, BackfillBatchRequest request, String runId) {
        HistoricalDataExtractor<T> extractor = (HistoricalDataExtractor<T>) extractors.get(family);
        if (extractor == null) {
            log.error("No HistoricalDataExtractor registered for domain {}", family);
            return DomainBackfillReport.builder()
                    .domain(family)
                    .status(BackfillRunStatus.FAILED)
                    .dryRun(request.isDryRun())
                    .discoveredCount(0)
                    .eligibleCount(0)
                    .indexedCount(0)
                    .skippedCount(0)
                    .failedCount(0)
                    .errorDetails(List.of("No extractor registered for family " + family))
                    .build();
        }

        boolean dryRun = request.isDryRun();
        int batchSize = request.getEffectiveBatchSize();
        Long maxRecords = request.getMaxRecords();

        BackfillCheckpoint checkpoint = getOrCreateCheckpoint(runId, family, request.getStartFromId(), dryRun);

        checkpoint.setStatus(BackfillRunStatus.IN_PROGRESS);
        checkpoint.setStartedAt(LocalDateTime.now());
        if (!dryRun) {
            saveCheckpoint(checkpoint);
        }

        Long cursor = checkpoint.getLastProcessedId();
        long domainDiscovered = checkpoint.getDiscoveredCount();
        long domainEligible = checkpoint.getEligibleCount();
        long domainIndexed = checkpoint.getIndexedCount();
        long domainSkipped = checkpoint.getSkippedCount();
        long domainFailed = checkpoint.getFailedCount();

        DomainBackfillReport domainReport = DomainBackfillReport.builder()
                .domain(family)
                .dryRun(dryRun)
                .status(BackfillRunStatus.IN_PROGRESS)
                .lastProcessedId(cursor)
                .build();

        log.info("Processing backfill domain {} [cursor: {}, batchSize: {}, dryRun: {}]", family, cursor, batchSize, dryRun);

        try {
            boolean hasMore = true;
            long recordsProcessedInDomain = 0;

            while (hasMore) {
                int fetchSize = batchSize;
                if (maxRecords != null) {
                    long remaining = maxRecords - recordsProcessedInDomain;
                    if (remaining <= 0) break;
                    if (remaining < fetchSize) fetchSize = (int) remaining;
                }

                List<T> batch = extractor.extractBatch(cursor, fetchSize);

                if (batch == null || batch.isEmpty()) {
                    log.debug("Domain {} extraction reached EOF at cursor {}", family, cursor);
                    break;
                }

                domainDiscovered += batch.size();
                recordsProcessedInDomain += batch.size();

                List<SearchDocumentEnvelope> eligibleEnvelopes = new ArrayList<>();

                SearchDataDeletionService deletionService = deletionServiceProvider != null ? deletionServiceProvider.getIfAvailable() : null;
                SearchEntityType entityType = mapFamilyToEntityType(family);

                for (T record : batch) {
                    Long recordId = extractor.extractId(record);
                    if (recordId != null && recordId > cursor) {
                        cursor = recordId;
                    }

                    // Anti-resurrection safeguard: suppress tombstoned entities
                    if (deletionService != null && entityType != null && recordId != null && deletionService.isTombstoned(entityType, recordId, 0L)) {
                        domainSkipped++;
                        log.info("Suppressed tombstoned entity {} (id={}) during historical backfill", entityType, recordId);
                        continue;
                    }

                    if (extractor.isEligible(record)) {
                        try {
                            SearchDocumentEnvelope envelope = extractor.mapToDocument(record);
                            eligibleEnvelopes.add(envelope);
                            domainEligible++;
                        } catch (Exception e) {
                            log.error("Failed mapping record ID {} for domain {}: {}", recordId, family, e.getMessage(), e);
                            domainFailed++;
                            domainReport.addError("Map error on " + family + " ID " + recordId + ": " + e.getMessage());
                        }
                    } else {
                        domainSkipped++;
                        log.trace("Record ID {} ineligible for domain {}", recordId, family);
                    }
                }

                if (!eligibleEnvelopes.isEmpty()) {
                    BatchIndexResult indexResult;
                    if (request.getTargetIndex() != null && !request.getTargetIndex().isBlank()) {
                        indexResult = batchIndexer.indexBatch(family, request.getTargetIndex().trim(), eligibleEnvelopes, dryRun);
                    } else {
                        indexResult = batchIndexer.indexBatch(family, eligibleEnvelopes, dryRun);
                    }

                    if (indexResult != null) {
                        domainIndexed += indexResult.getIndexedCount();
                        domainFailed += indexResult.getFailedCount();

                        if (indexResult.hasErrors()) {
                            indexResult.getErrorMessages().forEach(domainReport::addError);
                        }
                    }
                }

                // Update checkpoint after batch
                checkpoint.setLastProcessedId(cursor);
                checkpoint.setDiscoveredCount(domainDiscovered);
                checkpoint.setEligibleCount(domainEligible);
                checkpoint.setIndexedCount(domainIndexed);
                checkpoint.setSkippedCount(domainSkipped);
                checkpoint.setFailedCount(domainFailed);

                if (!dryRun) {
                    saveCheckpoint(checkpoint);
                }

                if (batch.size() < fetchSize) {
                    hasMore = false;
                }
            }

            BackfillRunStatus finalStatus = (domainFailed > 0)
                    ? BackfillRunStatus.COMPLETED_WITH_ERRORS
                    : BackfillRunStatus.COMPLETED;

            checkpoint.setStatus(finalStatus);
            checkpoint.setCompletedAt(LocalDateTime.now());
            if (!dryRun) {
                saveCheckpoint(checkpoint);
            }

            domainReport.setStatus(finalStatus);
            domainReport.setLastProcessedId(cursor);
            domainReport.setDiscoveredCount(domainDiscovered);
            domainReport.setEligibleCount(domainEligible);
            domainReport.setIndexedCount(domainIndexed);
            domainReport.setSkippedCount(domainSkipped);
            domainReport.setFailedCount(domainFailed);

            log.info("Completed domain {} [status: {}, discovered: {}, eligible: {}, indexed: {}, skipped: {}, failed: {}]",
                    family, finalStatus, domainDiscovered, domainEligible, domainIndexed, domainSkipped, domainFailed);

        } catch (Exception e) {
            log.error("Catastrophic error in backfill domain {}: {}", family, e.getMessage(), e);
            checkpoint.setStatus(BackfillRunStatus.FAILED);
            checkpoint.setErrorMessage(e.getMessage());
            checkpoint.setCompletedAt(LocalDateTime.now());
            if (!dryRun) {
                saveCheckpoint(checkpoint);
            }

            domainReport.setStatus(BackfillRunStatus.FAILED);
            domainReport.addError("Catastrophic domain failure: " + e.getMessage());
        }

        return domainReport;
    }

    private BackfillCheckpoint getOrCreateCheckpoint(String runId, IndexFamily domain, Long startFromOverride, boolean dryRun) {
        if (!dryRun) {
            Optional<BackfillCheckpoint> existing = checkpointRepository.findByRunIdAndDomain(runId, domain);
            if (existing.isPresent()) {
                BackfillCheckpoint cp = existing.get();
                if (startFromOverride != null) {
                    cp.setLastProcessedId(startFromOverride);
                }
                return cp;
            }
        }

        return BackfillCheckpoint.builder()
                .runId(runId)
                .domain(domain)
                .lastProcessedId(startFromOverride != null ? startFromOverride : 0L)
                .status(BackfillRunStatus.NOT_STARTED)
                .dryRun(dryRun)
                .build();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveCheckpoint(BackfillCheckpoint checkpoint) {
        try {
            checkpointRepository.save(checkpoint);
        } catch (Exception e) {
            log.error("Failed to persist backfill checkpoint for run {} domain {}: {}",
                    checkpoint.getRunId(), checkpoint.getDomain(), e.getMessage(), e);
        }
    }

    private List<IndexFamily> resolveTargetDomains(IndexFamily requestedDomain) {
        if (requestedDomain != null) {
            return List.of(requestedDomain);
        }
        return List.of(IndexFamily.CANDIDATE, IndexFamily.JOB, IndexFamily.COMPANY, IndexFamily.DOCUMENT);
    }

    private SearchEntityType mapFamilyToEntityType(IndexFamily family) {
        if (family == null) return null;
        return switch (family) {
            case JOB -> SearchEntityType.JOB;
            case CANDIDATE -> SearchEntityType.CANDIDATE;
            case COMPANY -> SearchEntityType.COMPANY;
            case DOCUMENT -> SearchEntityType.DOCUMENT;
        };
    }
}

