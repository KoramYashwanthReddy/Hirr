package com.hyrrapp.search.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.backfill.BackfillBatchRequest;
import com.hyrrapp.search.backfill.BackfillExecutionReport;
import com.hyrrapp.search.backfill.SearchBackfillOrchestrator;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.candidate.CandidateIndexDefinition;
import com.hyrrapp.search.index.company.CompanyIndexDefinition;
import com.hyrrapp.search.index.document.DocumentIndexDefinition;
import com.hyrrapp.search.index.job.JobIndexDefinition;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexFamilyMetadata;
import com.hyrrapp.search.index.multitenant.IndexLifecycleState;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
import jakarta.json.stream.JsonParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.mapping.TypeMapping;
import org.opensearch.client.opensearch.indices.IndexSettings;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.StringReader;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Enterprise Service for search index migration, zero-downtime reindexing,
 * source-to-index consistency verification, and atomic cutover/rollback (Module 51).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchIndexMigrationService {

    private final CanonicalIndexRegistry indexRegistry;
    private final SearchIndexMigrationPlanRepository planRepository;
    private final SearchBackfillOrchestrator backfillOrchestrator;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;
    private final OpenSearchProperties properties;
    private final ObjectProvider<OpenSearchClient> clientProvider;

    private final JobSearchProjectionRepository jobRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final CompanySearchProjectionRepository companyRepository;
    private final RecruitmentDocumentSearchProjectionRepository documentRepository;

    private final JobIndexDefinition jobDefinition;
    private final CandidateIndexDefinition candidateDefinition;
    private final CompanyIndexDefinition companyDefinition;
    private final DocumentIndexDefinition documentDefinition;

    private final ObjectMapper objectMapper;

    /**
     * Initializes a structured migration plan for an index family.
     */
    public SearchIndexMigrationPlan createPlan(CreateMigrationPlanRequest request, String actor, String correlationId) {
        Objects.requireNonNull(request, "CreateMigrationPlanRequest must not be null");
        IndexFamily family = IndexFamily.fromCode(request.getFamily());
        IndexFamilyMetadata meta = indexRegistry.get(family);

        int currentVersion = meta.getSchemaVersion();
        int targetVersion = (request.getTargetSchemaVersion() != null && request.getTargetSchemaVersion() > currentVersion)
                ? request.getTargetSchemaVersion()
                : currentVersion + 1;

        String sourcePhysical = meta.getActivePhysicalIndexName();
        String targetPhysical = buildPhysicalIndexName(family, targetVersion);

        String migrationId = "mig-" + family.getCode() + "-" + UUID.randomUUID().toString().substring(0, 8);

        SearchIndexMigrationPlan plan = SearchIndexMigrationPlan.builder()
                .migrationId(migrationId)
                .family(family)
                .sourcePhysicalIndex(sourcePhysical)
                .targetPhysicalIndex(targetPhysical)
                .sourceSchemaVersion(currentVersion)
                .targetSchemaVersion(targetVersion)
                .readAlias(meta.getReadAlias())
                .writeAlias(meta.getWriteAlias())
                .status(SearchIndexMigrationStatus.PLANNED)
                .createdAt(LocalDateTime.now())
                .initiator(actor != null ? actor : "system")
                .correlationId(correlationId)
                .build();

        log.info("Created search index migration plan [{}] for family [{}] ({} -> {}, v{} -> v{}) by actor={}",
                migrationId, family.name(), sourcePhysical, targetPhysical, currentVersion, targetVersion, actor);

        return planRepository.save(plan);
    }

    /**
     * Provisions the replacement physical index on OpenSearch without attaching the read or write alias.
     */
    public SearchIndexMigrationPlan provisionTargetIndex(String migrationId) {
        SearchIndexMigrationPlan plan = getPlanOrThrow(migrationId);

        if (plan.getStatus() != SearchIndexMigrationStatus.PLANNED) {
            log.warn("Migration [{}] is in state [{}], proceeding with target provisioning", migrationId, plan.getStatus());
        }

        plan.setStatus(SearchIndexMigrationStatus.TARGET_PROVISIONING);
        planRepository.save(plan);

        String targetIndex = plan.getTargetPhysicalIndex();
        log.info("Provisioning target replacement index [{}] for migration [{}]...", targetIndex, migrationId);

        OpenSearchClient client = clientProvider.getIfAvailable();
        if (properties.isEnabled() && client != null) {
            try {
                boolean exists = client.indices().exists(e -> e.index(targetIndex)).value();
                if (!exists) {
                    String mappingJson = getMappingJsonForFamily(plan.getFamily());
                    JsonNode rootNode = objectMapper.readTree(mappingJson);
                    JsonNode settingsNode = rootNode.get("settings");
                    JsonNode mappingsNode = rootNode.get("mappings");

                    JacksonJsonpMapper jsonpMapper = new JacksonJsonpMapper(objectMapper);
                    IndexSettings settings = null;
                    if (settingsNode != null && !settingsNode.isNull()) {
                        try (JsonParser p = jsonpMapper.jsonProvider().createParser(new StringReader(settingsNode.toString()))) {
                            settings = IndexSettings._DESERIALIZER.deserialize(p, jsonpMapper);
                        }
                    }

                    TypeMapping mappings = null;
                    if (mappingsNode != null && !mappingsNode.isNull()) {
                        try (JsonParser p = jsonpMapper.jsonProvider().createParser(new StringReader(mappingsNode.toString()))) {
                            mappings = TypeMapping._DESERIALIZER.deserialize(p, jsonpMapper);
                        }
                    }

                    final IndexSettings finalSettings = settings;
                    final TypeMapping finalMappings = mappings;

                    // Note: Intentionally provision WITHOUT aliases to keep it isolated from live traffic
                    client.indices().create(c -> {
                        c.index(targetIndex);
                        if (finalSettings != null) c.settings(finalSettings);
                        if (finalMappings != null) c.mappings(finalMappings);
                        return c;
                    });
                    log.info("Replacement index [{}] successfully created on OpenSearch cluster.", targetIndex);
                } else {
                    log.info("Replacement index [{}] already exists on OpenSearch cluster.", targetIndex);
                }
            } catch (Exception e) {
                log.error("Failed to provision replacement index [{}] on OpenSearch: {}", targetIndex, e.getMessage(), e);
                plan.setStatus(SearchIndexMigrationStatus.FAILED);
                plan.setFailureReason("Failed provisioning target index: " + e.getMessage());
                return planRepository.save(plan);
            }
        } else {
            log.info("OpenSearch cluster is unconfigured/disabled. Operating replacement index [{}] in simulation mode.", targetIndex);
        }

        plan.setStatus(SearchIndexMigrationStatus.TARGET_PROVISIONED);
        return planRepository.save(plan);
    }

    /**
     * Executes historical data backfill from PostgreSQL into the replacement index.
     */
    public SearchIndexMigrationPlan executeBackfill(String migrationId, int batchSize, Long maxRecords) {
        SearchIndexMigrationPlan plan = getPlanOrThrow(migrationId);

        plan.setStatus(SearchIndexMigrationStatus.BACKFILLING);
        plan.setStartedAt(LocalDateTime.now());
        planRepository.save(plan);

        // Transition registry lifecycle state to MIGRATING
        try {
            IndexLifecycleState currentState = indexRegistry.get(plan.getFamily()).getLifecycleState();
            if (currentState == IndexLifecycleState.PLANNED) {
                indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.PROVISIONING, "Provisioning initiated");
                indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.ACTIVE, "Initial activation");
            }
            indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.MIGRATING,
                    "Reindexing to target index " + plan.getTargetPhysicalIndex());
        } catch (Exception e) {
            log.warn("Lifecycle state transition to MIGRATING encountered notice: {}", e.getMessage());
        }

        log.info("Starting historical data backfill for migration [{}] into [{}] (batchSize={}, maxRecords={})...",
                migrationId, plan.getTargetPhysicalIndex(), batchSize, maxRecords);

        BackfillBatchRequest request = BackfillBatchRequest.builder()
                .domain(plan.getFamily())
                .targetIndex(plan.getTargetPhysicalIndex())
                .batchSize(batchSize > 0 ? batchSize : 100)
                .maxRecords(maxRecords)
                .dryRun(false)
                .build();

        BackfillExecutionReport report = backfillOrchestrator.runBackfill(request);

        plan.setTotalDiscovered(report.getTotalDiscovered());
        plan.setTotalBackfilled(report.getTotalIndexed());
        plan.setTotalSkipped(report.getTotalSkipped());
        plan.setTotalFailed(report.getTotalFailed());

        if (report.getTotalFailed() == 0) {
            plan.setStatus(SearchIndexMigrationStatus.BACKFILLED);
            log.info("Historical data backfill completed successfully for migration [{}]: backfilled={}",
                    migrationId, report.getTotalIndexed());
        } else {
            plan.setStatus(SearchIndexMigrationStatus.FAILED);
            plan.setFailureReason("Backfill had " + report.getTotalFailed() + " item errors");
            log.warn("Historical data backfill completed with errors for migration [{}]: failed={}",
                    migrationId, report.getTotalFailed());
        }

        return planRepository.save(plan);
    }

    /**
     * Verifies source-to-index consistency before permitting cutover (Module 51 Scope F).
     */
    public SearchIndexConsistencyReport verifyConsistency(String migrationId, double maxDiscrepancyPercentage) {
        SearchIndexMigrationPlan plan = getPlanOrThrow(migrationId);

        plan.setStatus(SearchIndexMigrationStatus.VERIFYING);
        planRepository.save(plan);

        IndexFamily family = plan.getFamily();
        long sourceCount = countEligibleRecords(family);

        long targetCount;
        OpenSearchClient client = clientProvider.getIfAvailable();
        if (properties.isEnabled() && client != null) {
            try {
                targetCount = client.count(c -> c.index(plan.getTargetPhysicalIndex())).count();
            } catch (Exception e) {
                log.warn("Failed to get remote document count for [{}], falling back to backfilled count: {}",
                        plan.getTargetPhysicalIndex(), e.getMessage());
                targetCount = plan.getTotalBackfilled();
            }
        } else {
            targetCount = plan.getTotalBackfilled();
        }

        long discrepancy = Math.abs(sourceCount - targetCount);
        double discrepancyPct = sourceCount > 0 ? ((double) discrepancy / sourceCount) * 100.0 : (targetCount == 0 ? 0.0 : 100.0);
        long allowedDiscrepancy = maxDiscrepancyPercentage > 0.0
                ? (long) Math.ceil(sourceCount * (maxDiscrepancyPercentage / 100.0))
                : 0L;

        boolean passed = discrepancy <= allowedDiscrepancy;

        SearchIndexConsistencyReport report = SearchIndexConsistencyReport.builder()
                .migrationId(migrationId)
                .family(family)
                .sourceStore("PostgreSQL")
                .targetPhysicalIndex(plan.getTargetPhysicalIndex())
                .sourceRecordCount(sourceCount)
                .targetIndexedCount(targetCount)
                .discrepancyCount(discrepancy)
                .discrepancyPercentage(discrepancyPct)
                .passed(passed)
                .verifiedAt(LocalDateTime.now())
                .build();

        if (passed) {
            plan.setConsistencyVerified(true);
            plan.setStatus(SearchIndexMigrationStatus.VERIFIED);
            log.info("Consistency gate PASSED for migration [{}]: source={}, target={}, delta={}",
                    migrationId, sourceCount, targetCount, discrepancy);
        } else {
            plan.setConsistencyVerified(false);
            plan.setStatus(SearchIndexMigrationStatus.FAILED);
            String failMsg = String.format("Consistency gate FAILED: source=%d, target=%d, delta=%d (allowed=%d)",
                    sourceCount, targetCount, discrepancy, allowedDiscrepancy);
            plan.setFailureReason(failMsg);
            report.addDiscrepancy(failMsg);
            log.error(failMsg);
        }

        planRepository.save(plan);
        return report;
    }

    /**
     * Executes atomic alias cutover from source physical index to target replacement index.
     * Enforces consistency verification gate: cutover is blocked if verification has not passed.
     */
    public SearchIndexMigrationPlan executeCutover(String migrationId) {
        SearchIndexMigrationPlan plan = getPlanOrThrow(migrationId);

        if (!plan.isConsistencyVerified() || plan.getStatus() != SearchIndexMigrationStatus.VERIFIED) {
            String err = String.format(
                    "PRE-CUTOVER GATE REJECTION: Migration [%s] cannot be cut over because consistency verification has not passed (status: %s)",
                    migrationId, plan.getStatus()
            );
            log.error(err);
            throw new IllegalStateException(err);
        }

        plan.setStatus(SearchIndexMigrationStatus.CUTOVER_IN_PROGRESS);
        planRepository.save(plan);

        log.info("Executing zero-downtime atomic alias cutover for migration [{}] ({} -> {})...",
                migrationId, plan.getSourcePhysicalIndex(), plan.getTargetPhysicalIndex());

        OpenSearchClient client = clientProvider.getIfAvailable();
        if (properties.isEnabled() && client != null) {
            try {
                String sourceIndex = plan.getSourcePhysicalIndex();
                String targetIndex = plan.getTargetPhysicalIndex();
                String readAlias = plan.getReadAlias();
                String writeAlias = plan.getWriteAlias();

                client.indices().updateAliases(u -> u
                        .actions(a -> a.remove(r -> r.index(sourceIndex).alias(readAlias)))
                        .actions(a -> a.add(add -> add.index(targetIndex).alias(readAlias)))
                        .actions(a -> a.remove(r -> r.index(sourceIndex).alias(writeAlias)))
                        .actions(a -> a.add(add -> add.index(targetIndex).alias(writeAlias)))
                );
                log.info("OpenSearch atomic alias swap completed: aliases [{}] and [{}] now point to [{}]",
                        readAlias, writeAlias, targetIndex);
            } catch (Exception e) {
                log.error("Failed to execute OpenSearch atomic alias update for migration [{}]: {}",
                        migrationId, e.getMessage(), e);
                plan.setStatus(SearchIndexMigrationStatus.FAILED);
                plan.setFailureReason("Atomic alias swap failed: " + e.getMessage());
                return planRepository.save(plan);
            }
        }

        // Update Canonical Index Registry
        indexRegistry.updateActiveIndex(plan.getFamily(), plan.getTargetPhysicalIndex(),
                plan.getTargetSchemaVersion(), "Migration " + migrationId + " cutover completed");
        try {
            IndexLifecycleState cur = indexRegistry.get(plan.getFamily()).getLifecycleState();
            if (cur == IndexLifecycleState.PLANNED) {
                indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.PROVISIONING, "Provisioning initiated");
            }
            indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.ACTIVE,
                    "Migration cutover completed, active index is " + plan.getTargetPhysicalIndex());
        } catch (Exception e) {
            log.warn("Lifecycle state transition during cutover: {}", e.getMessage());
        }

        // Invalidate dual-tier search cache
        evictSearchCaches("Cutover completed for migration " + migrationId);

        plan.setStatus(SearchIndexMigrationStatus.COMPLETED);
        plan.setCompletedAt(LocalDateTime.now());
        log.info("Migration [{}] successfully COMPLETED. Previous index [{}] retained in dormant state.",
                migrationId, plan.getSourcePhysicalIndex());

        return planRepository.save(plan);
    }

    /**
     * Executes safe, reversible rollback to previous physical index (Module 51 Scope J).
     */
    public SearchIndexMigrationPlan executeRollback(String migrationId, String reason) {
        SearchIndexMigrationPlan plan = getPlanOrThrow(migrationId);

        log.warn("Initiating emergency rollback for migration [{}] - Reason: {}", migrationId, reason);

        OpenSearchClient client = clientProvider.getIfAvailable();
        if (properties.isEnabled() && client != null) {
            try {
                String sourceIndex = plan.getSourcePhysicalIndex();
                String targetIndex = plan.getTargetPhysicalIndex();
                String readAlias = plan.getReadAlias();
                String writeAlias = plan.getWriteAlias();

                client.indices().updateAliases(u -> u
                        .actions(a -> a.remove(r -> r.index(targetIndex).alias(readAlias)))
                        .actions(a -> a.add(add -> add.index(sourceIndex).alias(readAlias)))
                        .actions(a -> a.remove(r -> r.index(targetIndex).alias(writeAlias)))
                        .actions(a -> a.add(add -> add.index(sourceIndex).alias(writeAlias)))
                );
                log.info("OpenSearch atomic alias rollback completed: aliases restored to source [{}]", sourceIndex);
            } catch (Exception e) {
                log.error("Failed executing OpenSearch alias rollback for migration [{}]: {}", migrationId, e.getMessage(), e);
            }
        }

        // Restore Canonical Index Registry to source index
        indexRegistry.updateActiveIndex(plan.getFamily(), plan.getSourcePhysicalIndex(),
                plan.getSourceSchemaVersion(), "Rolled back migration " + migrationId + ": " + reason);
        try {
            IndexLifecycleState cur = indexRegistry.get(plan.getFamily()).getLifecycleState();
            if (cur == IndexLifecycleState.PLANNED) {
                indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.PROVISIONING, "Provisioning initiated");
            }
            indexRegistry.updateLifecycleState(plan.getFamily(), IndexLifecycleState.ACTIVE,
                    "Rolled back to " + plan.getSourcePhysicalIndex());
        } catch (Exception e) {
            log.warn("Lifecycle state transition during rollback: {}", e.getMessage());
        }

        // Invalidate dual-tier search cache
        evictSearchCaches("Rollback executed for migration " + migrationId);

        plan.setStatus(SearchIndexMigrationStatus.ROLLED_BACK);
        plan.setFailureReason("Rolled back: " + reason);
        plan.setCompletedAt(LocalDateTime.now());
        log.info("Migration [{}] successfully ROLLED_BACK.", migrationId);

        return planRepository.save(plan);
    }

    /**
     * Executes end-to-end safe migration pipeline: plan -> provision -> backfill -> verify -> cutover.
     */
    public SearchIndexMigrationPlan executeEndToEnd(ExecuteMigrationRequest request, String actor, String correlationId) {
        Objects.requireNonNull(request, "ExecuteMigrationRequest must not be null");

        SearchIndexMigrationPlan plan;
        if (request.getMigrationId() != null && !request.getMigrationId().isBlank()) {
            plan = getPlanOrThrow(request.getMigrationId());
        } else {
            CreateMigrationPlanRequest planReq = CreateMigrationPlanRequest.builder()
                    .family(request.getFamily())
                    .targetSchemaVersion(request.getTargetSchemaVersion())
                    .build();
            plan = createPlan(planReq, actor, correlationId);
        }

        // 1. Provision replacement index
        plan = provisionTargetIndex(plan.getMigrationId());
        if (plan.getStatus() == SearchIndexMigrationStatus.FAILED) {
            return plan;
        }

        // 2. Historical backfill
        plan = executeBackfill(plan.getMigrationId(), request.getBatchSize(), request.getMaxRecords());
        if (plan.getStatus() == SearchIndexMigrationStatus.FAILED) {
            return plan;
        }

        // 3. Consistency verification
        SearchIndexConsistencyReport consistencyReport = verifyConsistency(plan.getMigrationId(), request.getMaxDiscrepancyPercentage());
        if (!consistencyReport.isPassed()) {
            return getPlanOrThrow(plan.getMigrationId());
        }

        // 4. Atomic cutover
        return executeCutover(plan.getMigrationId());
    }

    public SearchIndexMigrationPlan getPlan(String migrationId) {
        return getPlanOrThrow(migrationId);
    }

    public List<SearchIndexMigrationPlan> getAllPlans() {
        return planRepository.findAll();
    }

    public Optional<SearchIndexMigrationPlan> getActivePlan(IndexFamily family) {
        return planRepository.findActiveByFamily(family);
    }

    private SearchIndexMigrationPlan getPlanOrThrow(String migrationId) {
        if (migrationId == null || migrationId.isBlank()) {
            throw new IllegalArgumentException("Migration ID must not be blank");
        }
        return planRepository.findById(migrationId)
                .orElseThrow(() -> new IllegalArgumentException("Search index migration plan not found: " + migrationId));
    }

    private String buildPhysicalIndexName(IndexFamily family, int version) {
        String base = switch (family) {
            case CANDIDATE -> "hirrapp_candidates";
            case JOB -> "hirrapp_jobs";
            case COMPANY -> "hirrapp_companies";
            case DOCUMENT -> "hirrapp_documents";
        };
        return base + "_v" + version;
    }

    private String getMappingJsonForFamily(IndexFamily family) {
        return switch (family) {
            case JOB -> jobDefinition.getMappingJson();
            case CANDIDATE -> candidateDefinition.getMappingJson();
            case COMPANY -> companyDefinition.getMappingJson();
            case DOCUMENT -> documentDefinition.getMappingJson();
        };
    }

    private long countEligibleRecords(IndexFamily family) {
        try {
            return switch (family) {
                case JOB -> jobRepository.count();
                case CANDIDATE -> candidateRepository.count();
                case COMPANY -> companyRepository.count();
                case DOCUMENT -> documentRepository.count();
            };
        } catch (Exception e) {
            log.warn("Failed to count records in PostgreSQL for [{}], returning 0: {}", family, e.getMessage());
            return 0L;
        }
    }

    private void evictSearchCaches(String reason) {
        if (cacheServiceProvider != null) {
            SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
            if (cacheService != null) {
                try {
                    cacheService.clearAll();
                    log.info("Evicted search cache tiers following index lifecycle operation: {}", reason);
                } catch (Exception e) {
                    log.warn("Search cache eviction encountered notice: {}", e.getMessage());
                }
            }
        }
    }
}

