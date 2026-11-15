package com.hyrrapp.modules.support.delivery.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.CommunicationDeliveryService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CommunicationDeliveryServiceImpl implements CommunicationDeliveryService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/communication-delivery-tracking-catalog.json";

    private static final Pattern SENSITIVE_TOKEN_PATTERN = Pattern.compile("(?i)(bearer\\s+[A-Za-z0-9._~+/-]+=*|password=['\"]?[^'\"\\s]+|token=['\"]?[^'\"\\s]+|secret=['\"]?[^'\"\\s]+)");

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, CommunicationDeliveryDto> deliveryMap = new ConcurrentHashMap<>();
    private final Map<String, RetryPolicyConfigDto> policyMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        loadCatalogAndPolicies();
    }

    private synchronized void loadCatalogAndPolicies() {
        // Safe default policies
        policyMap.put("EMAIL", RetryPolicyConfigDto.builder()
                .channel("EMAIL").maxAttempts(4).initialDelayMs(1000).multiplier(2.0).maxDelayMs(60000).jitterEnabled(true).build());
        policyMap.put("IN_APP", RetryPolicyConfigDto.builder()
                .channel("IN_APP").maxAttempts(3).initialDelayMs(500).multiplier(2.0).maxDelayMs(15000).jitterEnabled(true).build());
        policyMap.put("LIVE_CHAT", RetryPolicyConfigDto.builder()
                .channel("LIVE_CHAT").maxAttempts(3).initialDelayMs(250).multiplier(2.0).maxDelayMs(5000).jitterEnabled(false).build());

        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Communication delivery catalog not found at {}, using defaults", CATALOG_RESOURCE);
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                JsonNode policiesNode = root.path("retryPolicies");
                if (policiesNode.isObject()) {
                    policiesNode.fields().forEachRemaining(entry -> {
                        String ch = entry.getKey();
                        JsonNode pNode = entry.getValue();
                        policyMap.put(ch.toUpperCase(), RetryPolicyConfigDto.builder()
                                .channel(ch.toUpperCase())
                                .maxAttempts(pNode.path("maxAttempts").asInt(3))
                                .initialDelayMs(pNode.path("initialDelayMs").asLong(1000))
                                .multiplier(pNode.path("multiplier").asDouble(2.0))
                                .maxDelayMs(pNode.path("maxDelayMs").asLong(30000))
                                .jitterEnabled(pNode.path("jitterEnabled").asBoolean(true))
                                .build());
                    });
                }

                JsonNode seedNode = root.path("seedDeliveries");
                if (seedNode.isArray()) {
                    for (JsonNode item : seedNode) {
                        String id = item.path("id").asText();
                        String commId = item.path("communicationId").asText();
                        String channel = item.path("channel").asText("EMAIL");
                        String ticketRef = item.path("ticketReference").asText(null);
                        String recipient = item.path("recipient").asText();
                        String statusStr = item.path("status").asText("PENDING");
                        DeliveryState state = parseDeliveryState(statusStr);
                        int attemptCount = item.path("attemptCount").asInt(0);
                        int maxAttempts = item.path("maxAttempts").asInt(3);
                        String failClassStr = item.path("lastFailureClassification").asText(null);
                        FailureClassification failureClassification = failClassStr != null ? FailureClassification.valueOf(failClassStr) : null;
                        String lastError = item.path("lastErrorMessage").asText(null);
                        String provRef = item.path("providerReference").asText(null);
                        String idempKey = item.path("providerIdempotencyKey").asText("IDEMP-" + id);
                        String tenant = item.path("tenantId").asText("global");
                        String corrId = item.path("correlationId").asText("CORR-" + id);

                        CommunicationDeliveryDto dto = CommunicationDeliveryDto.builder()
                                .id(id)
                                .communicationId(commId)
                                .channel(channel.toUpperCase())
                                .ticketReference(ticketRef)
                                .recipient(recipient)
                                .status(state)
                                .attemptCount(attemptCount)
                                .maxAttempts(maxAttempts)
                                .lastFailureClassification(failureClassification)
                                .lastErrorMessage(lastError)
                                .providerReference(provRef)
                                .providerIdempotencyKey(idempKey)
                                .tenantId(tenant)
                                .correlationId(corrId)
                                .createdAt(Instant.now().minusSeconds(1800))
                                .build();

                        // Add baseline attempt history if attemptCount > 0
                        if (attemptCount > 0) {
                            for (int i = 1; i <= attemptCount; i++) {
                                DeliveryState attemptState = (i == attemptCount) ? state : DeliveryState.FAILED_RETRYABLE;
                                dto.getAttempts().add(DeliveryAttemptRecordDto.builder()
                                        .attemptId("ATMP-" + id + "-" + i)
                                        .deliveryId(id)
                                        .attemptNumber(i)
                                        .startedAt(Instant.now().minusSeconds(1800 - (i * 120)))
                                        .completedAt(Instant.now().minusSeconds(1800 - (i * 120) - 2))
                                        .outcomeState(attemptState)
                                        .failureClassification(i == attemptCount ? failureClassification : FailureClassification.TRANSIENT_NETWORK)
                                        .sanitizedDiagnostics(i == attemptCount ? lastError : "Network connection reset during dispatch")
                                        .providerResponseCode(i == attemptCount ? (failureClassification == FailureClassification.PROVIDER_THROTTLED ? "429" : "503") : "504")
                                        .correlationId(corrId)
                                        .build());
                            }
                        }

                        deliveryMap.put(id, dto);
                    }
                }
                log.info("Initialized CommunicationDeliveryService with {} deliveries and {} policies",
                        deliveryMap.size(), policyMap.size());
            }
        } catch (Exception e) {
            log.error("Failed to load communication delivery catalog, using defaults", e);
        }
    }

    @Override
    public CommunicationDeliveryDto registerDelivery(CreateCommunicationDeliveryRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("CreateCommunicationDeliveryRequest cannot be null");
        }
        if (request.getChannel() == null || request.getChannel().isBlank()) {
            throw new IllegalArgumentException("Channel is required");
        }
        if (request.getCommunicationId() == null || request.getCommunicationId().isBlank()) {
            throw new IllegalArgumentException("CommunicationId is required");
        }

        String channel = request.getChannel().toUpperCase();
        String idempotencyKey = request.getProviderIdempotencyKey();
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            idempotencyKey = "IDEMP-" + channel + "-" + request.getCommunicationId();
        }

        // Idempotency check: prevent duplicate deliveries for the same idempotency key or communication
        final String searchKey = idempotencyKey;
        for (CommunicationDeliveryDto existing : deliveryMap.values()) {
            if (searchKey.equalsIgnoreCase(existing.getProviderIdempotencyKey()) ||
                    (channel.equalsIgnoreCase(existing.getChannel()) && request.getCommunicationId().equalsIgnoreCase(existing.getCommunicationId()))) {
                log.info("Idempotent hit: Returning existing communication delivery {}", existing.getId());
                return existing;
            }
        }

        RetryPolicyConfigDto policy = policyMap.getOrDefault(channel, policyMap.get("EMAIL"));
        int maxAttempts = policy != null ? policy.getMaxAttempts() : 3;

        String id = "CDEL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase() + "-" + channel.substring(0, Math.min(3, channel.length()));
        String corrId = request.getCorrelationId() != null ? request.getCorrelationId() : "CORR-" + UUID.randomUUID().toString().substring(0, 8);

        CommunicationDeliveryDto dto = CommunicationDeliveryDto.builder()
                .id(id)
                .communicationId(request.getCommunicationId())
                .channel(channel)
                .ticketReference(request.getTicketReference())
                .recipient(sanitizeString(request.getRecipient()))
                .status(DeliveryState.PENDING)
                .attemptCount(0)
                .maxAttempts(maxAttempts)
                .providerIdempotencyKey(idempotencyKey)
                .tenantId(request.getTenantId() != null ? request.getTenantId() : "global")
                .correlationId(corrId)
                .createdAt(Instant.now())
                .attempts(new ArrayList<>())
                .build();

        deliveryMap.put(id, dto);
        log.info("Registered new communication delivery {} for channel {}", id, channel);
        return dto;
    }

    @Override
    public CommunicationDeliveryDto recordAttempt(RecordDeliveryAttemptRequest request) {
        if (request == null || request.getDeliveryId() == null) {
            throw new IllegalArgumentException("RecordDeliveryAttemptRequest and deliveryId are required");
        }

        CommunicationDeliveryDto delivery = deliveryMap.get(request.getDeliveryId());
        if (delivery == null) {
            throw new IllegalArgumentException("Delivery record not found: " + request.getDeliveryId());
        }

        DeliveryState targetOutcome = request.getOutcomeState() != null ? request.getOutcomeState() : DeliveryState.FAILED_RETRYABLE;

        synchronized (delivery) {
            DeliveryState currentState = delivery.getStatus();

            // Validate state transition
            if (!currentState.canTransitionTo(targetOutcome) && !currentState.canTransitionTo(DeliveryState.PROCESSING)) {
                throw new InvalidDeliveryStateTransitionException(currentState, targetOutcome);
            }

            int newAttemptCount = delivery.getAttemptCount() + 1;
            delivery.setAttemptCount(newAttemptCount);
            delivery.setLastAttemptAt(Instant.now());
            delivery.setLastFailureClassification(request.getFailureClassification());

            String sanitizedDiagnostics = sanitizeDiagnostics(request.getDiagnostics());
            delivery.setLastErrorMessage(sanitizedDiagnostics);

            if (request.getProviderReference() != null && !request.getProviderReference().isBlank()) {
                delivery.setProviderReference(request.getProviderReference());
            }

            DeliveryAttemptRecordDto attemptRecord = DeliveryAttemptRecordDto.builder()
                    .attemptId("ATMP-" + delivery.getId() + "-" + newAttemptCount)
                    .deliveryId(delivery.getId())
                    .attemptNumber(newAttemptCount)
                    .startedAt(delivery.getLastAttemptAt())
                    .completedAt(Instant.now())
                    .outcomeState(targetOutcome)
                    .failureClassification(request.getFailureClassification())
                    .sanitizedDiagnostics(sanitizedDiagnostics)
                    .providerResponseCode(request.getProviderResponseCode())
                    .correlationId(request.getCorrelationId() != null ? request.getCorrelationId() : delivery.getCorrelationId())
                    .build();

            delivery.getAttempts().add(attemptRecord);

            // Determine final or next state based on classification and attempts
            if (targetOutcome == DeliveryState.DELIVERED || targetOutcome == DeliveryState.ACCEPTED_BY_PROVIDER) {
                delivery.setStatus(targetOutcome);
                delivery.setCompletedAt(Instant.now());
                delivery.setNextRetryAt(null);
            } else if (targetOutcome == DeliveryState.FAILED_PERMANENT ||
                    (request.getFailureClassification() != null && request.getFailureClassification().isPermanent())) {
                delivery.setStatus(DeliveryState.FAILED_PERMANENT);
                delivery.setNextRetryAt(null);
                delivery.setCompletedAt(Instant.now());
            } else if (targetOutcome == DeliveryState.DEAD_LETTERED || newAttemptCount >= delivery.getMaxAttempts()) {
                // Retry limit reached -> Dead-Letter
                delivery.setStatus(DeliveryState.DEAD_LETTERED);
                delivery.setNextRetryAt(null);
                log.warn("Delivery {} reached max attempts ({}) or dead-lettered, transitioned to DEAD_LETTERED",
                        delivery.getId(), delivery.getMaxAttempts());
            } else {
                // Eligible for retry -> Calculate exponential backoff
                delivery.setStatus(DeliveryState.RETRY_SCHEDULED);
                RetryPolicyConfigDto policy = policyMap.getOrDefault(delivery.getChannel(), policyMap.get("EMAIL"));
                long delayMs = policy != null ? policy.calculateDelayMs(newAttemptCount) : 1000L;
                delivery.setNextRetryAt(Instant.now().plusMillis(delayMs));
                log.info("Scheduled retry for delivery {} (attempt {}) in {} ms", delivery.getId(), newAttemptCount, delayMs);
            }

            return delivery;
        }
    }

    @Override
    public Optional<CommunicationDeliveryDto> getDeliveryById(String deliveryId) {
        if (deliveryId == null || deliveryId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(deliveryMap.get(deliveryId));
    }

    @Override
    public List<CommunicationDeliveryDto> listDeliveries(String channel, DeliveryState status, String ticketReference, int page, int size) {
        return deliveryMap.values().stream()
                .filter(d -> channel == null || channel.isBlank() || d.getChannel().equalsIgnoreCase(channel))
                .filter(d -> status == null || d.getStatus() == status)
                .filter(d -> ticketReference == null || ticketReference.isBlank() || ticketReference.equalsIgnoreCase(d.getTicketReference()))
                .sorted(Comparator.comparing(CommunicationDeliveryDto::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .skip((long) Math.max(0, page) * Math.max(1, size))
                .limit(Math.max(1, size))
                .collect(Collectors.toList());
    }

    @Override
    public CommunicationDeliveryDto retryDelivery(String deliveryId, String reason, String actor) {
        CommunicationDeliveryDto delivery = deliveryMap.get(deliveryId);
        if (delivery == null) {
            throw new IllegalArgumentException("Delivery record not found: " + deliveryId);
        }

        synchronized (delivery) {
            DeliveryState current = delivery.getStatus();
            // Manual recovery is allowed from DEAD_LETTERED, FAILED_RETRYABLE, UNKNOWN_OUTCOME, or FAILED_PERMANENT
            if (current != DeliveryState.DEAD_LETTERED &&
                    current != DeliveryState.FAILED_RETRYABLE &&
                    current != DeliveryState.UNKNOWN_OUTCOME &&
                    current != DeliveryState.FAILED_PERMANENT) {
                throw new IllegalStateException("Delivery " + deliveryId + " in status " + current + " is not eligible for manual retry");
            }

            delivery.setStatus(DeliveryState.RETRY_SCHEDULED);
            delivery.setRecoveryReason(sanitizeString(reason != null ? reason : "Manual operator retry triggered"));
            delivery.setRecoveredBy(actor != null ? actor : "SUPPORT_OPERATOR");
            delivery.setNextRetryAt(Instant.now()); // Immediate retry eligibility

            log.info("Manual retry scheduled for delivery {} by {} with reason: {}", deliveryId, actor, reason);
            return delivery;
        }
    }

    @Override
    public CommunicationDeliveryDto cancelDelivery(String deliveryId, String reason, String actor) {
        CommunicationDeliveryDto delivery = deliveryMap.get(deliveryId);
        if (delivery == null) {
            throw new IllegalArgumentException("Delivery record not found: " + deliveryId);
        }

        synchronized (delivery) {
            DeliveryState current = delivery.getStatus();
            if (current != DeliveryState.PENDING &&
                    current != DeliveryState.RETRY_SCHEDULED &&
                    current != DeliveryState.DEAD_LETTERED &&
                    current != DeliveryState.FAILED_RETRYABLE) {
                throw new IllegalStateException("Delivery " + deliveryId + " in status " + current + " cannot be cancelled");
            }

            delivery.setStatus(DeliveryState.CANCELLED);
            delivery.setNextRetryAt(null);
            delivery.setCompletedAt(Instant.now());
            delivery.setRecoveryReason(sanitizeString(reason != null ? reason : "Delivery cancelled by operator"));
            delivery.setRecoveredBy(actor != null ? actor : "SUPPORT_OPERATOR");

            log.info("Delivery {} cancelled by {} with reason: {}", deliveryId, actor, reason);
            return delivery;
        }
    }

    @Override
    public CommunicationDeliveryDto deadLetterDelivery(String deliveryId, String reason, String actor) {
        CommunicationDeliveryDto delivery = deliveryMap.get(deliveryId);
        if (delivery == null) {
            throw new IllegalArgumentException("Delivery record not found: " + deliveryId);
        }

        synchronized (delivery) {
            if (delivery.getStatus().isTerminal()) {
                throw new IllegalStateException("Terminal delivery cannot be dead-lettered: " + deliveryId);
            }

            delivery.setStatus(DeliveryState.DEAD_LETTERED);
            delivery.setNextRetryAt(null);
            delivery.setRecoveryReason(sanitizeString(reason != null ? reason : "Quarantined by operator"));
            delivery.setRecoveredBy(actor != null ? actor : "SUPPORT_OPERATOR");

            log.info("Delivery {} quarantined to DEAD_LETTERED by {}", deliveryId, actor);
            return delivery;
        }
    }

    @Override
    public CommunicationDeliverySummaryDto getOperationalSummary() {
        long total = deliveryMap.size();
        long pending = 0;
        long processing = 0;
        long accepted = 0;
        long delivered = 0;
        long retryScheduled = 0;
        long failedRetryable = 0;
        long failedPermanent = 0;
        long deadLetter = 0;
        long cancelled = 0;
        long unknownOutcome = 0;

        Map<String, Long> channelBreakdown = new HashMap<>();

        for (CommunicationDeliveryDto d : deliveryMap.values()) {
            channelBreakdown.merge(d.getChannel(), 1L, Long::sum);

            switch (d.getStatus()) {
                case PENDING -> pending++;
                case PROCESSING -> processing++;
                case ACCEPTED_BY_PROVIDER -> accepted++;
                case DELIVERED -> delivered++;
                case RETRY_SCHEDULED -> retryScheduled++;
                case FAILED_RETRYABLE -> failedRetryable++;
                case FAILED_PERMANENT -> failedPermanent++;
                case DEAD_LETTERED -> deadLetter++;
                case CANCELLED -> cancelled++;
                case UNKNOWN_OUTCOME -> unknownOutcome++;
            }
        }

        return CommunicationDeliverySummaryDto.builder()
                .totalDeliveries(total)
                .pendingCount(pending)
                .processingCount(processing)
                .acceptedCount(accepted)
                .deliveredCount(delivered)
                .retryScheduledCount(retryScheduled)
                .failedRetryableCount(failedRetryable)
                .failedPermanentCount(failedPermanent)
                .deadLetterCount(deadLetter)
                .cancelledCount(cancelled)
                .unknownOutcomeCount(unknownOutcome)
                .channelBreakdown(channelBreakdown)
                .build();
    }

    @Override
    public List<RetryPolicyConfigDto> getRetryPolicies() {
        return new ArrayList<>(policyMap.values());
    }

    @Override
    public RetryPolicyConfigDto updateRetryPolicy(String channel, RetryPolicyConfigDto updatedPolicy) {
        if (channel == null || updatedPolicy == null) {
            throw new IllegalArgumentException("Channel and policy cannot be null");
        }
        updatedPolicy.setChannel(channel.toUpperCase());
        updatedPolicy.validate();
        policyMap.put(channel.toUpperCase(), updatedPolicy);
        log.info("Updated retry policy for channel {}", channel.toUpperCase());
        return updatedPolicy;
    }

    private DeliveryState parseDeliveryState(String status) {
        if (status == null) return DeliveryState.PENDING;
        try {
            return DeliveryState.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DeliveryState.PENDING;
        }
    }

    private String sanitizeDiagnostics(String raw) {
        if (raw == null) return null;
        String sanitized = SENSITIVE_TOKEN_PATTERN.matcher(raw).replaceAll("[REDACTED_SECRET]");
        if (sanitized.length() > 1024) {
            sanitized = sanitized.substring(0, 1021) + "...";
        }
        return sanitized;
    }

    private String sanitizeString(String raw) {
        if (raw == null) return null;
        return SENSITIVE_TOKEN_PATTERN.matcher(raw).replaceAll("[REDACTED]");
    }
}

