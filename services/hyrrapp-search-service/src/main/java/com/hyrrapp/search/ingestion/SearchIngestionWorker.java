package com.hyrrapp.search.ingestion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.*;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.SearchInboxEvent;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Core ingestion worker engine for HUSP search event processing.
 * <p>
 * Processes events from Kafka, applies structural validation, tenant isolation,
 * idempotency checks, stale-event guards, and performs deterministic OpenSearch updates.
 */
@Slf4j
@Service
public class SearchIngestionWorker {

    private final ObjectMapper objectMapper;
    private final ObjectProvider<OpenSearchClient> clientProvider;
    private final OpenSearchProperties openSearchProperties;
    private final SearchIngestionConsumerProperties consumerProperties;
    private final CanonicalIndexRegistry indexRegistry;
    private final SearchInboxEventRepository inboxEventRepository;
    private final JobSearchProjectionRepository jobSearchProjectionRepository;
    private final JobSearchDocumentMapper jobSearchDocumentMapper;
    private final SearchIngestionMetrics metrics;
    private final ObjectProvider<KafkaTemplate<String, String>> searchDltKafkaTemplateProvider;
    private final ObjectProvider<com.hyrrapp.search.cache.SearchCacheService> cacheServiceProvider;
    private final ObjectProvider<com.hyrrapp.search.privacy.SearchDataDeletionService> deletionServiceProvider;
    private final ObjectProvider<com.hyrrapp.search.reliability.SearchRetryExecutor> retryExecutorProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public SearchIngestionWorker(
            ObjectMapper objectMapper,
            ObjectProvider<OpenSearchClient> clientProvider,
            OpenSearchProperties openSearchProperties,
            SearchIngestionConsumerProperties consumerProperties,
            CanonicalIndexRegistry indexRegistry,
            SearchInboxEventRepository inboxEventRepository,
            JobSearchProjectionRepository jobSearchProjectionRepository,
            JobSearchDocumentMapper jobSearchDocumentMapper,
            SearchIngestionMetrics metrics,
            ObjectProvider<KafkaTemplate<String, String>> searchDltKafkaTemplateProvider,
            ObjectProvider<com.hyrrapp.search.cache.SearchCacheService> cacheServiceProvider,
            ObjectProvider<com.hyrrapp.search.privacy.SearchDataDeletionService> deletionServiceProvider,
            ObjectProvider<com.hyrrapp.search.reliability.SearchRetryExecutor> retryExecutorProvider) {
        this.objectMapper = objectMapper;
        this.clientProvider = clientProvider;
        this.openSearchProperties = openSearchProperties;
        this.consumerProperties = consumerProperties;
        this.indexRegistry = indexRegistry;
        this.inboxEventRepository = inboxEventRepository;
        this.jobSearchProjectionRepository = jobSearchProjectionRepository;
        this.jobSearchDocumentMapper = jobSearchDocumentMapper;
        this.metrics = metrics;
        this.searchDltKafkaTemplateProvider = searchDltKafkaTemplateProvider;
        this.cacheServiceProvider = cacheServiceProvider;
        this.deletionServiceProvider = deletionServiceProvider;
        this.retryExecutorProvider = retryExecutorProvider;
    }

    public SearchIngestionWorker(
            ObjectMapper objectMapper,
            ObjectProvider<OpenSearchClient> clientProvider,
            OpenSearchProperties openSearchProperties,
            SearchIngestionConsumerProperties consumerProperties,
            CanonicalIndexRegistry indexRegistry,
            SearchInboxEventRepository inboxEventRepository,
            JobSearchProjectionRepository jobSearchProjectionRepository,
            JobSearchDocumentMapper jobSearchDocumentMapper,
            SearchIngestionMetrics metrics,
            ObjectProvider<KafkaTemplate<String, String>> searchDltKafkaTemplateProvider,
            ObjectProvider<com.hyrrapp.search.cache.SearchCacheService> cacheServiceProvider,
            ObjectProvider<com.hyrrapp.search.privacy.SearchDataDeletionService> deletionServiceProvider) {
        this(objectMapper, clientProvider, openSearchProperties, consumerProperties, indexRegistry,
             inboxEventRepository, jobSearchProjectionRepository, jobSearchDocumentMapper,
             metrics, searchDltKafkaTemplateProvider, cacheServiceProvider, deletionServiceProvider, null);
    }

    public SearchIngestionWorker(
            ObjectMapper objectMapper,
            ObjectProvider<OpenSearchClient> clientProvider,
            OpenSearchProperties openSearchProperties,
            SearchIngestionConsumerProperties consumerProperties,
            CanonicalIndexRegistry indexRegistry,
            SearchInboxEventRepository inboxEventRepository,
            JobSearchProjectionRepository jobSearchProjectionRepository,
            JobSearchDocumentMapper jobSearchDocumentMapper,
            SearchIngestionMetrics metrics,
            ObjectProvider<KafkaTemplate<String, String>> searchDltKafkaTemplateProvider,
            ObjectProvider<com.hyrrapp.search.cache.SearchCacheService> cacheServiceProvider) {
        this(objectMapper, clientProvider, openSearchProperties, consumerProperties, indexRegistry,
             inboxEventRepository, jobSearchProjectionRepository, jobSearchDocumentMapper,
             metrics, searchDltKafkaTemplateProvider, cacheServiceProvider, null);
    }

    public SearchIngestionWorker(
            ObjectMapper objectMapper,
            ObjectProvider<OpenSearchClient> clientProvider,
            OpenSearchProperties openSearchProperties,
            SearchIngestionConsumerProperties consumerProperties,
            CanonicalIndexRegistry indexRegistry,
            SearchInboxEventRepository inboxEventRepository,
            JobSearchProjectionRepository jobSearchProjectionRepository,
            JobSearchDocumentMapper jobSearchDocumentMapper,
            SearchIngestionMetrics metrics,
            ObjectProvider<KafkaTemplate<String, String>> searchDltKafkaTemplateProvider) {
        this(objectMapper, clientProvider, openSearchProperties, consumerProperties, indexRegistry,
             inboxEventRepository, jobSearchProjectionRepository, jobSearchDocumentMapper,
             metrics, searchDltKafkaTemplateProvider, null, null);
    }

    /**
     * Ingests and processes a single Kafka consumer record.
     *
     * @param record consumer record from HUSP search topic
     * @return ingestion outcome classification
     */
    @Transactional
    public SearchIngestionResult processEvent(ConsumerRecord<String, String> record) {
        long startTime = System.nanoTime();
        String topic = record.topic();
        metrics.recordReceived(topic);

        // Step 1: Structural Validation & Deserialization
        JsonNode rootNode;
        try {
            rootNode = objectMapper.readTree(record.value());
            if (rootNode == null || !rootNode.isObject()) {
                throw new IllegalArgumentException("Record payload is not a valid JSON object");
            }
        } catch (Exception ex) {
            log.error("Failed to parse event JSON from topic={}, partition={}, offset={}: {}",
                    topic, record.partition(), record.offset(), ex.getMessage());
            routeToDeadLetterTopic(record, "MalformedJson: " + ex.getMessage());
            metrics.recordDltQuarantine(topic);
            return SearchIngestionResult.FAILED_POISON_QUARANTINED;
        }

        String eventId = extractHeaderOrField(record, HuspKafkaTopicCatalog.HEADER_EVENT_ID, rootNode, "eventId");
        String tenantIdStr = extractHeaderOrField(record, HuspKafkaTopicCatalog.HEADER_TENANT_ID, rootNode, "tenantId");
        String aggregateType = extractHeaderOrField(record, HuspKafkaTopicCatalog.HEADER_AGGREGATE_TYPE, rootNode, "aggregateType");
        String aggregateIdStr = extractHeaderOrField(record, HuspKafkaTopicCatalog.HEADER_AGGREGATE_ID, rootNode, "aggregateId");
        String actionStr = rootNode.has("action") ? rootNode.get("action").asText() : null;
        long aggregateVersion = rootNode.has("aggregateVersion") ? rootNode.get("aggregateVersion").asLong(0L) : 0L;

        if (eventId == null || tenantIdStr == null || aggregateType == null || aggregateIdStr == null || actionStr == null) {
            log.warn("Missing required event metadata for record at offset={}: eventId={}, tenantId={}, aggregateType={}, aggregateId={}, action={}",
                    record.offset(), eventId, tenantIdStr, aggregateType, aggregateIdStr, actionStr);
            routeToDeadLetterTopic(record, "MissingRequiredMetadata");
            metrics.recordDltQuarantine(topic);
            return SearchIngestionResult.FAILED_POISON_QUARANTINED;
        }

        Long tenantId;
        Long aggregateId;
        SearchOutboxAction action;
        try {
            tenantId = Long.parseLong(tenantIdStr);
            aggregateId = Long.parseLong(aggregateIdStr);
            action = SearchOutboxAction.valueOf(actionStr.toUpperCase());
        } catch (Exception ex) {
            log.warn("Invalid field formats in event {}: {}", eventId, ex.getMessage());
            routeToDeadLetterTopic(record, "InvalidFieldFormats: " + ex.getMessage());
            metrics.recordDltQuarantine(topic);
            return SearchIngestionResult.FAILED_POISON_QUARANTINED;
        }

        // Step 2: Tenant Isolation & Index Resolution
        IndexFamily indexFamily = resolveIndexFamily(aggregateType);
        if (indexFamily == null) {
            log.warn("Unsupported aggregateType {} in eventId={}", aggregateType, eventId);
            routeToDeadLetterTopic(record, "UnsupportedAggregateType: " + aggregateType);
            metrics.recordDltQuarantine(topic);
            return SearchIngestionResult.FAILED_POISON_QUARANTINED;
        }
        String targetWriteAlias = indexFamily.getWriteAlias();

        // Step 2b: Schema Version Governance (Module 53)
        String schemaVersionStr = extractHeaderOrField(record, HuspKafkaTopicCatalog.HEADER_SCHEMA_VERSION, rootNode, "schemaVersion");
        int schemaVersion = 1;
        if (schemaVersionStr != null && !schemaVersionStr.isBlank()) {
            try {
                schemaVersion = Integer.parseInt(schemaVersionStr.trim().replaceFirst("^[vV]", ""));
                if (schemaVersion < 1 || schemaVersion > 2) {
                    log.warn("Unsupported event schema version '{}' in eventId={}", schemaVersionStr, eventId);
                    routeToDeadLetterTopic(record, "UnsupportedSchemaVersion: " + schemaVersionStr);
                    metrics.recordDltQuarantine(topic);
                    return SearchIngestionResult.FAILED_POISON_QUARANTINED;
                }
            } catch (NumberFormatException nfe) {
                if (schemaVersionStr.startsWith("1.") || schemaVersionStr.equals("1")) {
                    schemaVersion = 1;
                } else if (schemaVersionStr.startsWith("2.") || schemaVersionStr.equals("2")) {
                    schemaVersion = 2;
                } else {
                    log.warn("Unparseable event schema version '{}' in eventId={}", schemaVersionStr, eventId);
                    routeToDeadLetterTopic(record, "UnsupportedSchemaVersion: " + schemaVersionStr);
                    metrics.recordDltQuarantine(topic);
                    return SearchIngestionResult.FAILED_POISON_QUARANTINED;
                }
            }
        }

        // Step 3: Idempotency & Stale-Event Check
        Optional<SearchInboxEvent> existingInbox = inboxEventRepository.findById(eventId);
        if (existingInbox.isPresent() && "PROCESSED".equals(existingInbox.get().getStatus())) {
            log.info("Duplicate event detected eventId={}. Skipping redundant indexing.", eventId);
            metrics.recordSkipped(topic, "duplicate");
            return SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE;
        }

        // Step 4: Action Execution
        SearchEntityType entityType = resolveEntityType(aggregateType);
        String docId = SearchDocumentId.of(entityType, aggregateId).getValue();

        // Anti-resurrection check: prevent stale replays of deleted entities
        com.hyrrapp.search.privacy.SearchDataDeletionService deletionService =
                (deletionServiceProvider != null) ? deletionServiceProvider.getIfAvailable() : null;
        if (action != SearchOutboxAction.DELETED && deletionService != null
                && deletionService.isTombstoned(entityType, aggregateId, aggregateVersion)) {
            log.info("Suppressed stale event for tombstoned entity {} (id={}, version={})",
                    entityType, aggregateId, aggregateVersion);
            metrics.recordSkipped(topic, "tombstoned_stale");
            return SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE;
        }

        try {
            if (action == SearchOutboxAction.DELETED) {
                if (deletionService != null) {
                    deletionService.deleteEntity(entityType, aggregateId, tenantId, aggregateVersion, "KAFKA_CDC_DELETE");
                    triggerCacheInvalidation(entityType, tenantId);
                } else {
                    executeOpenSearchDelete(targetWriteAlias, docId);
                    triggerCacheInvalidation(entityType, tenantId);
                }
                if (entityType == SearchEntityType.JOB) {
                    deleteJobProjection(aggregateId);
                }
                recordInboxEvent(eventId, aggregateType, aggregateIdStr, record.value(), "PROCESSED");
                metrics.recordDeleted(topic);
                metrics.recordDuration(topic, System.nanoTime() - startTime);
                return SearchIngestionResult.SUCCESS_DELETED;
            }

            // Create / Update / Status / Visibility changes
            JsonNode payloadNode = rootNode.has("payload") ? rootNode.get("payload") : rootNode;
            String status = payloadNode.has("status") ? payloadNode.get("status").asText().toUpperCase() : "ACTIVE";

            // Ineligibility guard: archived, draft, or deleted entities are not searchable
            if ("ARCHIVED".equals(status) || "DELETED".equals(status) || "DRAFT".equals(status) || "WITHDRAWN".equals(status)) {
                log.info("Entity {} is ineligible for search index (status={}). Removing derived document if present.", docId, status);
                if (deletionService != null) {
                    deletionService.deleteEntity(entityType, aggregateId, tenantId, aggregateVersion, "INELIGIBLE_" + status);
                } else {
                    executeOpenSearchDelete(targetWriteAlias, docId);
                    triggerCacheInvalidation(entityType, tenantId);
                }
                if (entityType == SearchEntityType.JOB) {
                    deleteJobProjection(aggregateId);
                }
                recordInboxEvent(eventId, aggregateType, aggregateIdStr, record.value(), "PROCESSED");
                metrics.recordSkipped(topic, "ineligible_" + status);
                metrics.recordDuration(topic, System.nanoTime() - startTime);
                return SearchIngestionResult.SUCCESS_SKIPPED_INELIGIBLE;
            }

            JobSearchProjection syncedJobProjection = (entityType == SearchEntityType.JOB)
                    ? upsertJobProjection(aggregateId, tenantId, payloadNode)
                    : null;
            SearchDocumentEnvelope envelope = buildDocumentEnvelope(
                    entityType, aggregateId, tenantId, payloadNode, aggregateVersion, schemaVersion, syncedJobProjection);
            envelope.validate();

            executeOpenSearchIndex(targetWriteAlias, envelope);
            recordInboxEvent(eventId, aggregateType, aggregateIdStr, record.value(), "PROCESSED");
            metrics.recordIndexed(topic);
            metrics.recordDuration(topic, System.nanoTime() - startTime);
            triggerCacheInvalidation(entityType, tenantId);
            return SearchIngestionResult.SUCCESS_INDEXED;

        } catch (Exception ex) {
            log.error("Failed to execute OpenSearch operation for eventId={}, docId={}: {}", eventId, docId, ex.getMessage(), ex);
            metrics.recordFailure(topic, "OpenSearchOperationFailed");
            throw new RuntimeException("OpenSearch indexing failure for event " + eventId + ": " + ex.getMessage(), ex);
        }
    }

    private SearchDocumentEnvelope buildDocumentEnvelope(
            SearchEntityType entityType,
            Long aggregateId,
            Long tenantId,
            JsonNode payload,
            long aggregateVersion,
            int schemaVersion,
            JobSearchProjection syncedJobProjection) {

        // Check authoritative local projection repository first if available
        if (entityType == SearchEntityType.JOB) {
            if (syncedJobProjection != null) {
                return jobSearchDocumentMapper.toDocument(syncedJobProjection);
            }
            Optional<JobSearchProjection> projOpt = jobSearchProjectionRepository.findById(aggregateId);
            if (projOpt.isPresent()) {
                return jobSearchDocumentMapper.toDocument(projOpt.get());
            }
        }

        // Construct from payload reference
        String title = payload.has("title") ? payload.get("title").asText() : "Untitled Document";
        String department = payload.has("department") ? payload.get("department").asText() : "";
        String employmentType = payload.has("employmentType") ? payload.get("employmentType").asText() : "";
        String status = payload.has("status") ? payload.get("status").asText() : "ACTIVE";

        String content = (title + " " + department + " " + employmentType).trim();

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id(SearchDocumentId.of(entityType, aggregateId).getValue())
                .entityType(entityType)
                .sourceId(aggregateId)
                .companyId(tenantId)
                .title(title)
                .content(content)
                .visibility(SearchVisibility.PUBLIC)
                .schemaVersion(schemaVersion)
                .sourceUpdatedAt(LocalDateTime.now())
                .build();

        envelope.addAttribute("department", department);
        envelope.addAttribute("employmentType", employmentType);
        envelope.addAttribute("status", status);
        envelope.addAttribute("version", aggregateVersion);
        envelope.addAttribute("schemaVersion", schemaVersion);

        return envelope;
    }

    private JobSearchProjection upsertJobProjection(Long aggregateId, Long tenantId, JsonNode payload) {
        if (payload == null || !payload.hasNonNull("title")) {
            return null;
        }
        Optional<JobSearchProjection> existingOpt = jobSearchProjectionRepository.findById(aggregateId);
        JobSearchProjection projection = existingOpt.orElseGet(() -> JobSearchProjection.builder()
                .id(aggregateId)
                .postedAt(LocalDateTime.now())
                .build());

        projection.setTitle(payload.get("title").asText());
        projection.setCompanyId(payload.hasNonNull("companyId") ? payload.get("companyId").asLong() : tenantId);
        projection.setCompanyName(payload.hasNonNull("companyName")
                ? payload.get("companyName").asText()
                : (projection.getCompanyName() != null ? projection.getCompanyName() : "Tenant-" + tenantId));
        if (payload.hasNonNull("location")) projection.setLocation(payload.get("location").asText());
        if (payload.hasNonNull("workMode")) projection.setWorkMode(payload.get("workMode").asText());
        if (payload.hasNonNull("employmentType")) projection.setEmploymentType(payload.get("employmentType").asText());
        if (payload.hasNonNull("experienceLevel")) projection.setExperienceLevel(payload.get("experienceLevel").asText());
        if (payload.hasNonNull("department")) projection.setDepartment(payload.get("department").asText());
        if (payload.hasNonNull("skills")) projection.setSkills(payload.get("skills").asText());
        if (payload.hasNonNull("salaryMin")) projection.setSalaryMin(payload.get("salaryMin").asInt());
        if (payload.hasNonNull("salaryMax")) projection.setSalaryMax(payload.get("salaryMax").asInt());
        if (payload.hasNonNull("currency")) projection.setCurrency(payload.get("currency").asText());
        if (payload.hasNonNull("description")) projection.setDescription(payload.get("description").asText());
        if (payload.hasNonNull("easyApply")) projection.setEasyApply(payload.get("easyApply").asBoolean());
        projection.setStatus(payload.hasNonNull("status") ? payload.get("status").asText().toUpperCase() : "ACTIVE");
        projection.setUpdatedAt(LocalDateTime.now());
        JobSearchProjection saved = jobSearchProjectionRepository.save(projection);
        return saved != null ? saved : projection;
    }

    private void deleteJobProjection(Long aggregateId) {
        if (jobSearchProjectionRepository.existsById(aggregateId)) {
            jobSearchProjectionRepository.deleteById(aggregateId);
        }
    }

    private void executeOpenSearchIndex(String targetIndex, SearchDocumentEnvelope doc) {
        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null || !openSearchProperties.isEnabled()) {
            log.debug("OpenSearch disabled or offline. Simulating index write for docId={}", doc.getId());
            return;
        }

        try {
            com.hyrrapp.search.reliability.SearchRetryExecutor retryExecutor =
                    retryExecutorProvider != null ? retryExecutorProvider.getIfAvailable() : null;
            if (retryExecutor != null) {
                retryExecutor.executeWithException("ingestion_index", () ->
                        client.index(idx -> idx
                                .index(targetIndex)
                                .id(doc.getId())
                                .document(doc)
                        )
                );
            } else {
                client.index(idx -> idx
                        .index(targetIndex)
                        .id(doc.getId())
                        .document(doc)
                );
            }
            log.info("Successfully indexed docId={} into OpenSearch index/alias={}", doc.getId(), targetIndex);
        } catch (Exception e) {
            throw new RuntimeException("OpenSearch index request failed for " + doc.getId() + ": " + e.getMessage(), e);
        }
    }

    private void executeOpenSearchDelete(String targetIndex, String docId) {
        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null || !openSearchProperties.isEnabled()) {
            log.debug("OpenSearch disabled or offline. Simulating delete for docId={}", docId);
            return;
        }

        try {
            com.hyrrapp.search.reliability.SearchRetryExecutor retryExecutor =
                    retryExecutorProvider != null ? retryExecutorProvider.getIfAvailable() : null;
            if (retryExecutor != null) {
                retryExecutor.executeWithException("ingestion_delete", () ->
                        client.delete(d -> d.index(targetIndex).id(docId))
                );
            } else {
                client.delete(d -> d.index(targetIndex).id(docId));
            }
            log.info("Successfully removed docId={} from OpenSearch index/alias={}", docId, targetIndex);
        } catch (OpenSearchException e) {
            if (e.status() == 404) {
                log.debug("DocId={} was already absent in OpenSearch (converged state)", docId);
            } else {
                throw new RuntimeException("OpenSearch delete request failed for " + docId + ": " + e.getMessage(), e);
            }
        } catch (Exception e) {
            throw new RuntimeException("OpenSearch delete request failed for " + docId + ": " + e.getMessage(), e);
        }
    }

    private void recordInboxEvent(String eventId, String aggregateType, String aggregateId, String payload, String status) {
        String safePayload = com.hyrrapp.search.privacy.SearchPrivacySanitizer.maskSensitiveText(payload);
        SearchInboxEvent inboxEvent = SearchInboxEvent.builder()
                .id(eventId)
                .eventType(aggregateType)
                .aggregateId(aggregateId)
                .payload(safePayload != null && safePayload.length() > 2000 ? safePayload.substring(0, 2000) : safePayload)
                .processedAt(LocalDateTime.now())
                .status(status)
                .build();
        inboxEventRepository.save(inboxEvent);
    }

    public void routeToDeadLetterTopic(ConsumerRecord<String, String> record, String reason) {
        if (!consumerProperties.isEnableDltRouting()) {
            log.warn("DLT routing disabled. Skipping DLT forward for record at offset={}", record.offset());
            return;
        }

        String dltTopic = record.topic().endsWith(".dlt") ? record.topic() : record.topic() + ".dlt";
        try {
            KafkaTemplate<String, String> template = searchDltKafkaTemplateProvider.getIfAvailable();
            if (template == null) {
                log.warn("KafkaTemplate unavailable for DLT forward of record at offset={}", record.offset());
                return;
            }
            ProducerRecord<String, String> dltRecord = new ProducerRecord<>(dltTopic, record.key(), record.value());
            dltRecord.headers().add(new RecordHeader("X-DLT-Reason", reason.getBytes(StandardCharsets.UTF_8)));
            dltRecord.headers().add(new RecordHeader("X-Original-Topic", record.topic().getBytes(StandardCharsets.UTF_8)));
            dltRecord.headers().add(new RecordHeader("X-Original-Partition", String.valueOf(record.partition()).getBytes(StandardCharsets.UTF_8)));
            dltRecord.headers().add(new RecordHeader("X-Original-Offset", String.valueOf(record.offset()).getBytes(StandardCharsets.UTF_8)));

            template.send(dltRecord);
            log.info("Quarantined poison event to DLT topic={}, reason={}", dltTopic, reason);
        } catch (Exception e) {
            log.error("Failed to forward poison event to DLT: {}", e.getMessage());
        }
    }

    private IndexFamily resolveIndexFamily(String aggregateType) {
        return switch (aggregateType.toUpperCase()) {
            case "JOB", "JOB_POSTING", "JOB_REQUISITION" -> IndexFamily.JOB;
            case "CANDIDATE", "PEOPLE", "APPLICANT" -> IndexFamily.CANDIDATE;
            case "COMPANY", "ORGANIZATION" -> IndexFamily.COMPANY;
            case "RECRUITMENT_CONTENT", "CONTENT", "DOCUMENT" -> IndexFamily.DOCUMENT;
            default -> null;
        };
    }

    private SearchEntityType resolveEntityType(String aggregateType) {
        return switch (aggregateType.toUpperCase()) {
            case "JOB", "JOB_POSTING", "JOB_REQUISITION" -> SearchEntityType.JOB;
            case "CANDIDATE", "PEOPLE", "APPLICANT" -> SearchEntityType.CANDIDATE;
            case "COMPANY", "ORGANIZATION" -> SearchEntityType.COMPANY;
            case "RECRUITMENT_CONTENT", "CONTENT", "DOCUMENT" -> SearchEntityType.DOCUMENT;
            default -> SearchEntityType.JOB;
        };
    }

    private void triggerCacheInvalidation(SearchEntityType entityType, Long tenantId) {
        if (cacheServiceProvider == null) return;
        try {
            com.hyrrapp.search.cache.SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
            if (cacheService != null) {
                if (entityType != null) {
                    cacheService.evictByDomain(entityType.getCode(), tenantId);
                    if (tenantId != null) {
                        cacheService.evictByDomain(entityType.getCode(), null);
                    }
                }
                if (tenantId != null) {
                    cacheService.evictByTenant(tenantId);
                }
            }
        } catch (Exception ex) {
            log.warn("Cache invalidation hook suppressed error for entityType={}, tenantId={}: {}", entityType, tenantId, ex.getMessage());
        }
    }

    private String extractHeaderOrField(ConsumerRecord<String, String> record, String headerName, JsonNode node, String fieldName) {
        Header header = record.headers().lastHeader(headerName);
        if (header != null && header.value() != null) {
            return new String(header.value(), StandardCharsets.UTF_8);
        }
        if (node.has(fieldName) && !node.get(fieldName).isNull()) {
            return node.get(fieldName).asText();
        }
        return null;
    }
}
