package com.hyrrapp.search.validation;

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
 * Enterprise orchestrator for HUSP search data validation, canonical schema verification,
 * source-to-index consistency, eligibility, tenant isolation, and privacy compliance.
 */
@Slf4j
@Service
public class SearchDataValidationOrchestrator {

    private final Map<IndexFamily, HistoricalDataExtractor<?>> extractors;
    private final CanonicalIndexRegistry indexRegistry;
    private final ValidationCheckpointRepository checkpointRepository;
    private final CanonicalSchemaValidator schemaValidator;
    private final PrivacyAndAllowlistValidator privacyValidator;
    private final TenantIsolationValidator tenantValidator;
    private final OpenSearchMappingValidator mappingValidator;
    private final OpenSearchProperties openSearchProperties;
    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final ValidationMetrics metrics;

    public SearchDataValidationOrchestrator(
            List<HistoricalDataExtractor<?>> extractorList,
            CanonicalIndexRegistry indexRegistry,
            ValidationCheckpointRepository checkpointRepository,
            CanonicalSchemaValidator schemaValidator,
            PrivacyAndAllowlistValidator privacyValidator,
            TenantIsolationValidator tenantValidator,
            OpenSearchMappingValidator mappingValidator,
            OpenSearchProperties openSearchProperties,
            ObjectProvider<OpenSearchClient> clientProvider,
            ValidationMetrics metrics) {

        this.extractors = extractorList.stream()
                .collect(Collectors.toMap(HistoricalDataExtractor::getSupportedFamily, Function.identity()));
        this.indexRegistry = indexRegistry;
        this.checkpointRepository = checkpointRepository;
        this.schemaValidator = schemaValidator;
        this.privacyValidator = privacyValidator;
        this.tenantValidator = tenantValidator;
        this.mappingValidator = mappingValidator;
        this.openSearchProperties = openSearchProperties;
        this.clientProvider = clientProvider;
        this.metrics = metrics;
    }

    /**
     * Executes validation across specified or all managed HUSP domains.
     */
    public ValidationExecutionReport runValidation(ValidationBatchRequest request) {
        if (request == null) {
            request = ValidationBatchRequest.builder().build();
        }

        String runId = (request.getRunId() != null && !request.getRunId().isBlank())
                ? request.getRunId().trim()
                : UUID.randomUUID().toString();
        request.setRunId(runId);

        log.info("Starting HUSP Search Data Validation Run [runId={}, domain={}, tenantId={}, batchSize={}]",
                runId, request.getDomain() != null ? request.getDomain() : "ALL",
                request.getTenantId(), request.getEffectiveBatchSize());

        long startNanos = System.nanoTime();
        LocalDateTime startedAt = LocalDateTime.now();

        List<IndexFamily> targetFamilies;
        if (request.getDomain() != null) {
            targetFamilies = Collections.singletonList(request.getDomain());
        } else {
            targetFamilies = Arrays.asList(IndexFamily.values());
        }

        Map<String, DomainValidationReport> domainReports = new LinkedHashMap<>();
        Map<ValidationSeverity, Long> severityCounts = new EnumMap<>(ValidationSeverity.class);
        Map<ValidationCategory, Long> categoryCounts = new EnumMap<>(ValidationCategory.class);
        for (ValidationSeverity s : ValidationSeverity.values()) severityCounts.put(s, 0L);
        for (ValidationCategory c : ValidationCategory.values()) categoryCounts.put(c, 0L);

        long totalSource = 0;
        long totalValid = 0;
        long totalInvalid = 0;
        long totalUnresolved = 0;
        long totalSkipped = 0;
        long totalErrors = 0;
        long totalFindings = 0;
        List<String> coverageLimitations = new ArrayList<>();

        for (IndexFamily family : targetFamilies) {
            try {
                DomainValidationReport report = validateDomain(family, request);
                domainReports.put(family.name(), report);

                totalSource += report.getScannedCount();
                totalValid += report.getValidCount();
                totalInvalid += report.getInvalidCount();
                totalUnresolved += report.getUnresolvedCount();
                totalSkipped += report.getSkippedCount();
                totalErrors += report.getErrorCount();
                totalFindings += report.getFindings().size();

                for (ValidationFinding f : report.getFindings()) {
                    severityCounts.put(f.getSeverity(), severityCounts.get(f.getSeverity()) + 1);
                    categoryCounts.put(f.getCategory(), categoryCounts.get(f.getCategory()) + 1);
                    metrics.recordFinding(family.name(), f.getSeverity(), f.getCategory());
                }

                if (report.getCoverageLimitations() != null) {
                    coverageLimitations.addAll(report.getCoverageLimitations());
                }
            } catch (Exception ex) {
                log.error("Fatal failure validating domain {}: {}", family, ex.getMessage(), ex);
                totalErrors++;
                domainReports.put(family.name(), DomainValidationReport.builder()
                        .domain(family)
                        .status(ValidationStatus.ERROR)
                        .findings(Collections.emptyList())
                        .coverageLimitations(List.of("Execution aborted due to unexpected exception: " + ex.getMessage()))
                        .errorMessage(ex.getMessage())
                        .build());
            }
        }

        LocalDateTime completedAt = LocalDateTime.now();
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        metrics.recordDuration("all", System.nanoTime() - startNanos);

        ValidationStatus overallStatus;
        if (totalErrors > 0) {
            overallStatus = ValidationStatus.ERROR;
        } else if (totalInvalid > 0) {
            overallStatus = ValidationStatus.INVALID;
        } else if (totalUnresolved > 0) {
            overallStatus = ValidationStatus.UNRESOLVED;
        } else {
            overallStatus = ValidationStatus.VALID;
        }

        return ValidationExecutionReport.builder()
                .runId(runId)
                .overallStatus(overallStatus)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .durationMs(durationMs)
                .totalSourceRecords(totalSource)
                .totalValid(totalValid)
                .totalInvalid(totalInvalid)
                .totalUnresolved(totalUnresolved)
                .totalSkipped(totalSkipped)
                .totalErrors(totalErrors)
                .totalFindings(totalFindings)
                .findingsBySeverity(severityCounts)
                .findingsByCategory(categoryCounts)
                .domainReports(domainReports)
                .coverageLimitations(coverageLimitations)
                .build();
    }

    /**
     * Bounded validation for a single domain family.
     */
    public DomainValidationReport validateDomain(IndexFamily family, ValidationBatchRequest request) {
        HistoricalDataExtractor<?> extractor = extractors.get(family);
        if (extractor == null) {
            throw new IllegalArgumentException("No registered historical extractor for domain " + family);
        }

        String runId = request.getRunId();
        int batchSize = request.getEffectiveBatchSize();
        Long maxRecords = request.getMaxRecords();
        String targetWriteAlias = family.getWriteAlias();

        ValidationCheckpoint checkpoint = getOrCreateCheckpoint(runId, family);
        checkpoint.setStartedAt(LocalDateTime.now());
        saveCheckpoint(checkpoint);

        metrics.recordRunStarted(family.name());

        List<ValidationFinding> allFindings = new ArrayList<>();
        List<String> coverageLimitations = new ArrayList<>();

        // 1. Validate OpenSearch Mappings & Aliases
        List<ValidationFinding> mappingFindings = mappingValidator.validateMapping(runId, family);
        allFindings.addAll(mappingFindings);

        Long lastId = checkpoint.getLastProcessedId();
        long scanned = checkpoint.getScannedCount();
        long valid = checkpoint.getValidCount();
        long invalid = checkpoint.getInvalidCount();
        long unresolved = checkpoint.getUnresolvedCount();
        long skipped = checkpoint.getSkippedCount();
        long error = checkpoint.getErrorCount();

        OpenSearchClient client = clientProvider.getIfAvailable();
        boolean clusterAvailable = (client != null && openSearchProperties.isEnabled());
        if (!clusterAvailable) {
            coverageLimitations.add(String.format("OpenSearch cluster offline or disabled for [%s]; live index comparison evaluated in simulation mode", family));
        }

        try {
            while (true) {
                if (maxRecords != null && scanned >= maxRecords) {
                    log.info("Reached maximum record scan limit ({}) for validation domain {}", maxRecords, family);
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
                        ValidationRecordResult result = evaluateRecord(
                                runId, family, extractor, record, recordId, targetWriteAlias,
                                request.getTenantId(), client, clusterAvailable
                        );

                        allFindings.addAll(result.findings());

                        switch (result.status()) {
                            case VALID -> valid++;
                            case INVALID -> invalid++;
                            case UNRESOLVED -> unresolved++;
                            case SKIPPED -> skipped++;
                            case ERROR -> error++;
                        }
                        metrics.recordRecordEvaluated(family.name(), result.status().name());

                    } catch (Exception ex) {
                        log.warn("Error evaluating record {} in domain {}: {}", recordId, family, ex.getMessage());
                        error++;
                        allFindings.add(ValidationFinding.builder()
                                .findingId(UUID.randomUUID().toString())
                                .runId(runId)
                                .ruleId("RULE_EVALUATION_ERROR")
                                .entityType(resolveEntityType(family))
                                .sourceId(recordId)
                                .indexName(targetWriteAlias)
                                .severity(ValidationSeverity.HIGH)
                                .category(ValidationCategory.CONSISTENCY)
                                .expectedStatus("SUCCESSFUL_EVALUATION")
                                .actualStatus("EXCEPTION: " + ex.getMessage())
                                .details("Unexpected exception evaluating source record: " + ex.getMessage())
                                .remediationRecommendation("Check application logs and record data integrity")
                                .detectedAt(LocalDateTime.now())
                                .build());
                    }
                }

                // Update checkpoint after each batch
                checkpoint.setLastProcessedId(lastId);
                checkpoint.setScannedCount(scanned);
                checkpoint.setValidCount(valid);
                checkpoint.setInvalidCount(invalid);
                checkpoint.setUnresolvedCount(unresolved);
                checkpoint.setSkippedCount(skipped);
                checkpoint.setErrorCount(error);
                checkpoint.setFindingsCount(allFindings.size());
                saveCheckpoint(checkpoint);
            }

            ValidationStatus domainStatus;
            if (error > 0) {
                domainStatus = ValidationStatus.ERROR;
            } else if (invalid > 0) {
                domainStatus = ValidationStatus.INVALID;
            } else if (unresolved > 0) {
                domainStatus = ValidationStatus.UNRESOLVED;
            } else {
                domainStatus = ValidationStatus.VALID;
            }

            checkpoint.setStatus(domainStatus);
            checkpoint.setCompletedAt(LocalDateTime.now());
            saveCheckpoint(checkpoint);

            metrics.recordRunCompleted(family.name(), domainStatus.name());

            return DomainValidationReport.builder()
                    .domain(family)
                    .status(domainStatus)
                    .scannedCount(scanned)
                    .validCount(valid)
                    .invalidCount(invalid)
                    .unresolvedCount(unresolved)
                    .skippedCount(skipped)
                    .errorCount(error)
                    .findings(allFindings)
                    .coverageLimitations(coverageLimitations)
                    .startedAt(checkpoint.getStartedAt())
                    .completedAt(checkpoint.getCompletedAt())
                    .build();

        } catch (Exception ex) {
            log.error("Fatal error during validation loop for domain {}: {}", family, ex.getMessage(), ex);
            checkpoint.setStatus(ValidationStatus.ERROR);
            checkpoint.setErrorMessage(ex.getMessage());
            checkpoint.setCompletedAt(LocalDateTime.now());
            saveCheckpoint(checkpoint);

            metrics.recordRunCompleted(family.name(), ValidationStatus.ERROR.name());

            return DomainValidationReport.builder()
                    .domain(family)
                    .status(ValidationStatus.ERROR)
                    .scannedCount(scanned)
                    .validCount(valid)
                    .invalidCount(invalid)
                    .unresolvedCount(unresolved)
                    .skippedCount(skipped)
                    .errorCount(error)
                    .findings(allFindings)
                    .coverageLimitations(List.of("Validation aborted: " + ex.getMessage()))
                    .errorMessage(ex.getMessage())
                    .startedAt(checkpoint.getStartedAt())
                    .completedAt(checkpoint.getCompletedAt())
                    .build();
        }
    }

    private ValidationRecordResult evaluateRecord(
            String runId,
            IndexFamily family,
            HistoricalDataExtractor<?> extractor,
            Object record,
            Long recordId,
            String targetIndex,
            Long tenantScope,
            OpenSearchClient client,
            boolean clusterAvailable) {

        List<ValidationFinding> recordFindings = new ArrayList<>();
        boolean isEligible = invokeIsEligible(extractor, record);
        SearchDocumentEnvelope expectedEnvelope = invokeMapToDocument(extractor, record);

        // 1. Tenant Scope Check
        if (tenantScope != null && family.isTenantScoped()) {
            Long recordTenantId = expectedEnvelope.getCompanyId();
            if (recordTenantId != null && !recordTenantId.equals(tenantScope)) {
                return new ValidationRecordResult(ValidationStatus.SKIPPED, Collections.emptyList());
            }
        }

        // 2. Canonical Schema Invariants
        List<ValidationFinding> schemaFindings = schemaValidator.validateDocument(runId, expectedEnvelope, targetIndex);
        recordFindings.addAll(schemaFindings);

        // 3. Privacy & Prohibited Field Invariants on Expected Envelope
        List<ValidationFinding> privacyFindings = privacyValidator.validatePrivacy(runId, expectedEnvelope, null, targetIndex);
        recordFindings.addAll(privacyFindings);

        // 4. Tenant Isolation Invariants
        List<ValidationFinding> tenantFindings = tenantValidator.validateTenantIsolation(runId, expectedEnvelope, family, tenantScope, targetIndex);
        recordFindings.addAll(tenantFindings);

        // 5. Source-to-Index Comparison with OpenSearch
        SearchEntityType entityType = resolveEntityType(family);
        String docId = SearchDocumentId.of(entityType, recordId).getValue();

        if (clusterAvailable) {
            try {
                GetResponse<JsonNode> response = client.get(g -> g.index(targetIndex).id(docId), JsonNode.class);

                if (!response.found()) {
                    if (isEligible) {
                        recordFindings.add(ValidationFinding.builder()
                                .findingId(UUID.randomUUID().toString())
                                .runId(runId)
                                .ruleId("RULE_CONSISTENCY_MISSING_DOCUMENT")
                                .entityType(entityType)
                                .sourceId(recordId)
                                .indexName(targetIndex)
                                .severity(ValidationSeverity.HIGH)
                                .category(ValidationCategory.CONSISTENCY)
                                .expectedStatus("DOCUMENT_PRESENT")
                                .actualStatus("DOCUMENT_NOT_FOUND_404")
                                .details("Authoritative record is eligible for search but missing from OpenSearch index")
                                .remediationRecommendation("Trigger search ingestion replay or reconciliation repair")
                                .detectedAt(LocalDateTime.now())
                                .build());
                    }
                } else {
                    // Document exists in OpenSearch
                    if (!isEligible) {
                        recordFindings.add(ValidationFinding.builder()
                                .findingId(UUID.randomUUID().toString())
                                .runId(runId)
                                .ruleId("RULE_ELIGIBILITY_INELIGIBLE_DOCUMENT_INDEXED")
                                .entityType(entityType)
                                .sourceId(recordId)
                                .indexName(targetIndex)
                                .severity(ValidationSeverity.HIGH)
                                .category(ValidationCategory.ELIGIBILITY)
                                .expectedStatus("DOCUMENT_PURGED")
                                .actualStatus("DOCUMENT_PRESENT")
                                .details("Authoritative record is ineligible (e.g. DRAFT/ARCHIVED/DELETED) but document remains indexed")
                                .remediationRecommendation("Purge ineligible document from OpenSearch index")
                                .detectedAt(LocalDateTime.now())
                                .build());
                    } else {
                        // Compare field consistency
                        JsonNode docNode = response.source();
                        if (docNode != null) {
                            // Check privacy on indexed json
                            List<ValidationFinding> indexedPrivacy = privacyValidator.validatePrivacy(runId, expectedEnvelope, docNode, targetIndex);
                            recordFindings.addAll(indexedPrivacy);

                            // Compare Title
                            if (docNode.has("title")) {
                                String indexedTitle = docNode.get("title").asText();
                                if (!expectedEnvelope.getTitle().equalsIgnoreCase(indexedTitle.trim())) {
                                    recordFindings.add(ValidationFinding.builder()
                                            .findingId(UUID.randomUUID().toString())
                                            .runId(runId)
                                            .ruleId("RULE_CONSISTENCY_TITLE_MISMATCH")
                                            .entityType(entityType)
                                            .sourceId(recordId)
                                            .indexName(targetIndex)
                                            .fieldName("title")
                                            .severity(ValidationSeverity.HIGH)
                                            .category(ValidationCategory.CONSISTENCY)
                                            .expectedStatus(expectedEnvelope.getTitle())
                                            .actualStatus(indexedTitle)
                                            .details(String.format("Indexed title '%s' does not match authoritative title '%s'", indexedTitle, expectedEnvelope.getTitle()))
                                            .remediationRecommendation("Reindex entity from PostgreSQL source")
                                            .detectedAt(LocalDateTime.now())
                                            .build());
                                }
                            }

                            // Compare Company/Tenant ID if applicable
                            if (family.isTenantScoped() && docNode.has("companyId")) {
                                long indexedCompanyId = docNode.get("companyId").asLong();
                                if (expectedEnvelope.getCompanyId() != null && expectedEnvelope.getCompanyId() != indexedCompanyId) {
                                    recordFindings.add(ValidationFinding.builder()
                                            .findingId(UUID.randomUUID().toString())
                                            .runId(runId)
                                            .ruleId("RULE_TENANT_COMPANY_ID_MISMATCH")
                                            .entityType(entityType)
                                            .sourceId(recordId)
                                            .indexName(targetIndex)
                                            .fieldName("companyId")
                                            .severity(ValidationSeverity.CRITICAL)
                                            .category(ValidationCategory.TENANT_ISOLATION)
                                            .expectedStatus(String.valueOf(expectedEnvelope.getCompanyId()))
                                            .actualStatus(String.valueOf(indexedCompanyId))
                                            .details("Indexed companyId differs from authoritative source companyId")
                                            .remediationRecommendation("Quarantine document and re-route under correct tenant scope")
                                            .detectedAt(LocalDateTime.now())
                                            .build());
                                }
                            }
                        }
                    }
                }
            } catch (OpenSearchException e) {
                if (e.status() != 404) {
                    log.warn("OpenSearch cluster query error for docId {}: {}", docId, e.getMessage());
                    return new ValidationRecordResult(ValidationStatus.UNRESOLVED, Collections.emptyList());
                }
            } catch (Exception e) {
                log.warn("OpenSearch transport failure querying docId {}: {}", docId, e.getMessage());
                return new ValidationRecordResult(ValidationStatus.UNRESOLVED, Collections.emptyList());
            }
        }

        ValidationStatus status = recordFindings.isEmpty() ? ValidationStatus.VALID : ValidationStatus.INVALID;
        return new ValidationRecordResult(status, recordFindings);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ValidationCheckpoint getOrCreateCheckpoint(String runId, IndexFamily domain) {
        return checkpointRepository.findByRunIdAndDomain(runId, domain)
                .orElseGet(() -> ValidationCheckpoint.builder()
                        .runId(runId)
                        .domain(domain)
                        .lastProcessedId(0L)
                        .status(ValidationStatus.VALID)
                        .startedAt(LocalDateTime.now())
                        .build());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveCheckpoint(ValidationCheckpoint checkpoint) {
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

    private record ValidationRecordResult(ValidationStatus status, List<ValidationFinding> findings) {}
}

