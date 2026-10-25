package com.hyrrapp.common.event;

import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Production implementation of EventIdempotencyGuard (Module 15 & 16).
 * Employs a 3-tier multi-layered deduplication architecture:
 * - L1: Distributed Redis Cache (`hirr:event:idempotency:{consumer}:{eventId}`)
 * - L2: High-performance bounded local ConcurrentHashMap memory cache
 * - L3: Durable PostgreSQL Consumer Inbox (`outbox_consumer_inbox`) with database-enforced unique constraint
 */
@Slf4j
@Component
public class DefaultEventIdempotencyGuard implements EventIdempotencyGuard {

    private static final int MAX_LOCAL_ENTRIES = 50_000;

    private final CacheService cacheService;
    private final ConsumerInboxRepository consumerInboxRepository;
    private final HyrrAppEventProperties properties;
    private final Map<String, Long> localDeduplicationCache = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public DefaultEventIdempotencyGuard(ObjectProvider<CacheService> cacheServiceProvider,
                                        ObjectProvider<ConsumerInboxRepository> consumerInboxRepositoryProvider,
                                        HyrrAppEventProperties properties) {
        this(cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null,
             consumerInboxRepositoryProvider != null ? consumerInboxRepositoryProvider.getIfAvailable() : null,
             properties);
    }

    public DefaultEventIdempotencyGuard(CacheService cacheService, HyrrAppEventProperties properties) {
        this(cacheService, null, properties);
    }

    public DefaultEventIdempotencyGuard(CacheService cacheService,
                                        ConsumerInboxRepository consumerInboxRepository,
                                        HyrrAppEventProperties properties) {
        this.cacheService = cacheService;
        this.consumerInboxRepository = consumerInboxRepository;
        this.properties = properties;
    }

    @Override
    public boolean isDuplicate(String eventId, String consumerName) {
        if (eventId == null || eventId.isBlank()) return false;
        String safeConsumer = consumerName != null ? consumerName : "default";
        String deduplicationKey = "hirr:event:idempotency:" + safeConsumer + ":" + eventId;

        // 1. Check Redis if available (L1 distributed cache)
        if (cacheService != null && cacheService.isAvailable()) {
            try {
                if (cacheService.hasKey(deduplicationKey)) {
                    log.debug("Duplicate event detected in Redis for key [{}]", deduplicationKey);
                    return true;
                }
            } catch (Exception ex) {
                log.warn("Failed to check Redis idempotency key [{}]: {}. Checking local fallback.", deduplicationKey, ex.getMessage());
            }
        }

        // 2. Check local in-memory deduplication fallback (L2 memory lookup)
        Long expiry = localDeduplicationCache.get(deduplicationKey);
        if (expiry != null) {
            if (Instant.now().getEpochSecond() < expiry) {
                log.debug("Duplicate event detected in local cache for key [{}]", deduplicationKey);
                return true;
            } else {
                localDeduplicationCache.remove(deduplicationKey);
            }
        }

        // 3. Check PostgreSQL Consumer Inbox (L3 durable persistence)
        if (consumerInboxRepository != null) {
            try {
                if (consumerInboxRepository.existsByEventIdAndConsumerName(eventId, safeConsumer)) {
                    log.debug("Duplicate event detected in PostgreSQL Consumer Inbox: eventId={}, consumer={}", eventId, safeConsumer);
                    long ttlSeconds = properties != null ? properties.getDeduplicationWindowSeconds() : 3600;
                    localDeduplicationCache.put(deduplicationKey, Instant.now().getEpochSecond() + ttlSeconds);
                    return true;
                }
            } catch (Exception ex) {
                log.warn("Failed to check PostgreSQL consumer inbox for eventId [{}]: {}", eventId, ex.getMessage());
            }
        }

        return false;
    }

    @Override
    public void markProcessed(String eventId, String consumerName) {
        if (eventId == null || eventId.isBlank()) return;
        String safeConsumer = consumerName != null ? consumerName : "default";
        String deduplicationKey = "hirr:event:idempotency:" + safeConsumer + ":" + eventId;
        long ttlSeconds = properties != null ? properties.getDeduplicationWindowSeconds() : 3600;

        // 1. Record in Redis (L1)
        if (cacheService != null && cacheService.isAvailable()) {
            try {
                cacheService.setString(deduplicationKey, "PROCESSED", ttlSeconds);
            } catch (Exception ex) {
                log.warn("Failed to set Redis idempotency key [{}]: {}", deduplicationKey, ex.getMessage());
            }
        }

        // 2. Record in local in-memory fallback (L2)
        if (localDeduplicationCache.size() >= MAX_LOCAL_ENTRIES) {
            pruneExpiredLocalEntries();
        }
        localDeduplicationCache.put(deduplicationKey, Instant.now().getEpochSecond() + ttlSeconds);

        // 3. Record in PostgreSQL Consumer Inbox (L3)
        if (consumerInboxRepository != null) {
            try {
                if (!consumerInboxRepository.existsByEventIdAndConsumerName(eventId, safeConsumer)) {
                    String tenantStr = null;
                    if (TenantContextHolder.getTenantId() != null) {
                        tenantStr = String.valueOf(TenantContextHolder.getTenantId());
                    }
                    ConsumerInboxEntity inboxRecord = ConsumerInboxEntity.builder()
                            .eventId(eventId)
                            .consumerName(safeConsumer)
                            .tenantId(tenantStr)
                            .processedAt(LocalDateTime.now())
                            .status("PROCESSED")
                            .build();
                    consumerInboxRepository.save(inboxRecord);
                    log.debug("Recorded event [{}] for consumer [{}] in PostgreSQL Consumer Inbox", eventId, safeConsumer);
                }
            } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                log.debug("Concurrent duplicate caught by Consumer Inbox unique constraint: eventId={}, consumer={}", eventId, safeConsumer);
            } catch (Exception ex) {
                log.warn("Failed to persist event [{}] to Consumer Inbox: {}", eventId, ex.getMessage());
            }
        }
    }

    private void pruneExpiredLocalEntries() {
        long now = Instant.now().getEpochSecond();
        localDeduplicationCache.entrySet().removeIf(e -> e.getValue() < now);
    }

    @Override
    public void clear() {
        localDeduplicationCache.clear();
    }
}
