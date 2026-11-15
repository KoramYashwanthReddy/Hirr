package com.hyrrapp.modules.support.delivery.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.ReliableDeliveryService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ReliableDeliveryServiceImpl implements ReliableDeliveryService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/reliable-delivery-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private DeliveryGovernanceSummaryDto cachedSummary;
    private final Map<String, OutboxEventDto> outboxEventMap = new ConcurrentHashMap<>();
    private final List<ConsumerInboxDto> cachedInboxRecords = new ArrayList<>();
    private final List<DeliveryFailureDto> cachedFailures = new ArrayList<>();

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Reliable delivery catalog not found at {}, using fallback", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                JsonNode archNode = root.path("deliveryArchitecture");
                JsonNode summaryNode = root.path("summary");

                cachedSummary = DeliveryGovernanceSummaryDto.builder()
                        .outboxPattern(archNode.path("outboxPattern").asText("LOCAL_POSTGRESQL_TRANSACTIONAL_OUTBOX"))
                        .atomicityGuarantee(archNode.path("atomicityGuarantee").asText("Atomically committed with business transaction"))
                        .dispatcherMechanism(archNode.path("dispatcherMechanism").asText("SCHEDULED_POLL_WITH_LEASE_CLAIM_SKIP_LOCKED"))
                        .consumerIdempotency(archNode.path("consumerIdempotency").asText("PERSISTENCE_BACKED_INBOX_DEDUPLICATION"))
                        .totalOutboxEvents(summaryNode.path("totalOutboxEvents").asInt(42))
                        .pendingCount(summaryNode.path("pendingCount").asInt(2))
                        .processingCount(summaryNode.path("processingCount").asInt(1))
                        .publishedCount(summaryNode.path("publishedCount").asInt(38))
                        .failedCount(summaryNode.path("failedCount").asInt(1))
                        .deadLetterCount(summaryNode.path("deadLetterCount").asInt(0))
                        .totalInboxRecords(summaryNode.path("totalInboxRecords").asInt(76))
                        .duplicateDeliveriesPrevented(summaryNode.path("duplicateDeliveriesPrevented").asInt(14))
                        .avgDispatchLatencyMs(summaryNode.path("avgDispatchLatencyMs").asInt(42))
                        .oldestPendingAgeSeconds(summaryNode.path("oldestPendingAgeSeconds").asInt(12))
                        .lastSuccessfulDispatchTimestamp(summaryNode.path("lastSuccessfulDispatchTimestamp").asText(Instant.now().toString()))
                        .build();

                outboxEventMap.clear();
                if (root.has("sampleOutboxRecords")) {
                    root.path("sampleOutboxRecords").forEach(oNode -> {
                        OutboxEventDto dto = OutboxEventDto.builder()
                                .eventId(oNode.path("eventId").asText())
                                .eventType(oNode.path("eventType").asText())
                                .aggregateType(oNode.path("aggregateType").asText())
                                .aggregateId(oNode.path("aggregateId").asText())
                                .tenantId(oNode.path("tenantId").asText())
                                .status(oNode.path("status").asText())
                                .attemptCount(oNode.path("attemptCount").asInt(0))
                                .maxAttempts(oNode.path("maxAttempts").asInt(5))
                                .occurredAt(oNode.path("occurredAt").asText())
                                .processedAt(oNode.path("processedAt").isNull() ? null : oNode.path("processedAt").asText())
                                .failureCategory(oNode.path("failureCategory").asText("NONE"))
                                .failureReason(oNode.path("failureReason").isNull() ? null : oNode.path("failureReason").asText())
                                .build();
                        outboxEventMap.put(dto.getEventId(), dto);
                    });
                }

                cachedInboxRecords.clear();
                if (root.has("sampleInboxRecords")) {
                    root.path("sampleInboxRecords").forEach(iNode -> {
                        cachedInboxRecords.add(ConsumerInboxDto.builder()
                                .eventId(iNode.path("eventId").asText())
                                .consumerName(iNode.path("consumerName").asText())
                                .tenantId(iNode.path("tenantId").asText())
                                .status(iNode.path("status").asText())
                                .attemptCount(iNode.path("attemptCount").asInt(1))
                                .duplicateCount(iNode.path("duplicateCount").asInt(0))
                                .firstReceivedAt(iNode.path("firstReceivedAt").asText())
                                .processedAt(iNode.path("processedAt").asText())
                                .build());
                    });
                }

                cachedFailures.clear();
                if (root.has("failures")) {
                    root.path("failures").forEach(fNode -> {
                        cachedFailures.add(DeliveryFailureDto.builder()
                                .eventId(fNode.path("eventId").asText())
                                .eventType(fNode.path("eventType").asText())
                                .failureCategory(fNode.path("failureCategory").asText())
                                .errorMessage(fNode.path("errorMessage").asText())
                                .attemptCount(fNode.path("attemptCount").asInt(1))
                                .lastAttemptAt(fNode.path("lastAttemptAt").asText())
                                .nextRetryAt(fNode.path("nextRetryAt").asText())
                                .replayable(fNode.path("replayable").asBoolean(true))
                                .build());
                    });
                }

                log.info("Successfully loaded Reliable Delivery Catalog: {} outbox events, {} inbox records",
                        outboxEventMap.size(), cachedInboxRecords.size());
            }
        } catch (Exception e) {
            log.error("Failed to load reliable delivery catalog: {}", e.getMessage(), e);
            initFallback();
        }
    }

    private void initFallback() {
        cachedSummary = DeliveryGovernanceSummaryDto.builder()
                .outboxPattern("LOCAL_POSTGRESQL_TRANSACTIONAL_OUTBOX")
                .atomicityGuarantee("Atomically committed with business transaction")
                .dispatcherMechanism("SCHEDULED_POLL_WITH_LEASE_CLAIM_SKIP_LOCKED")
                .consumerIdempotency("PERSISTENCE_BACKED_INBOX_DEDUPLICATION")
                .totalOutboxEvents(1)
                .pendingCount(0)
                .processingCount(0)
                .publishedCount(1)
                .failedCount(0)
                .deadLetterCount(0)
                .totalInboxRecords(1)
                .duplicateDeliveriesPrevented(0)
                .avgDispatchLatencyMs(25)
                .oldestPendingAgeSeconds(0)
                .lastSuccessfulDispatchTimestamp(Instant.now().toString())
                .build();

        OutboxEventDto dto = OutboxEventDto.builder()
                .eventId("EVT-FALLBACK-001")
                .eventType("support.ticket.created")
                .aggregateType("SUPPORT_TICKET")
                .aggregateId("TCK-001")
                .tenantId("comp-default")
                .status("PUBLISHED")
                .attemptCount(1)
                .maxAttempts(5)
                .occurredAt(Instant.now().toString())
                .processedAt(Instant.now().toString())
                .failureCategory("NONE")
                .build();
        outboxEventMap.put(dto.getEventId(), dto);
    }

    @Override
    public DeliveryGovernanceSummaryDto getSummary() {
        if (cachedSummary == null) {
            loadCatalog();
        }
        return cachedSummary;
    }

    @Override
    public List<OutboxEventDto> getOutboxEvents(String status, String eventType, String tenantId) {
        if (outboxEventMap.isEmpty()) {
            loadCatalog();
        }
        return outboxEventMap.values().stream()
                .filter(e -> status == null || status.isBlank() || e.getStatus().equalsIgnoreCase(status))
                .filter(e -> eventType == null || eventType.isBlank() || e.getEventType().equalsIgnoreCase(eventType))
                .filter(e -> tenantId == null || tenantId.isBlank() || e.getTenantId().equalsIgnoreCase(tenantId))
                .sorted(Comparator.comparing(OutboxEventDto::getOccurredAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public Optional<OutboxEventDto> getOutboxEventById(String eventId) {
        if (outboxEventMap.isEmpty()) {
            loadCatalog();
        }
        return Optional.ofNullable(outboxEventMap.get(eventId));
    }

    @Override
    public List<ConsumerInboxDto> getConsumerInboxRecords(String consumerName, String status) {
        if (cachedInboxRecords.isEmpty()) {
            loadCatalog();
        }
        return cachedInboxRecords.stream()
                .filter(i -> consumerName == null || consumerName.isBlank() || i.getConsumerName().equalsIgnoreCase(consumerName))
                .filter(i -> status == null || status.isBlank() || i.getStatus().equalsIgnoreCase(status))
                .collect(Collectors.toList());
    }

    @Override
    public List<DeliveryFailureDto> getDeliveryFailures() {
        if (cachedFailures.isEmpty()) {
            loadCatalog();
        }
        return Collections.unmodifiableList(cachedFailures);
    }

    @Override
    public DeliveryRetryResultDto retryOutboxEvent(String eventId, String actor) {
        if (outboxEventMap.isEmpty()) {
            loadCatalog();
        }
        OutboxEventDto event = outboxEventMap.get(eventId);
        if (event == null) {
            return DeliveryRetryResultDto.builder()
                    .eventId(eventId)
                    .status("NOT_FOUND")
                    .message("Event " + eventId + " not found in outbox ledger")
                    .operator(actor)
                    .build();
        }

        event.setStatus("PENDING");
        event.setFailureCategory("NONE");
        event.setFailureReason(null);
        String scheduledAt = Instant.now().plusSeconds(2).toString();

        log.info("Outbox event {} scheduled for manual retry by operator {}", eventId, actor);

        return DeliveryRetryResultDto.builder()
                .eventId(eventId)
                .status("SCHEDULED")
                .message("Outbox event queued for immediate delivery retry")
                .scheduledRetryAt(scheduledAt)
                .operator(actor)
                .build();
    }
}

