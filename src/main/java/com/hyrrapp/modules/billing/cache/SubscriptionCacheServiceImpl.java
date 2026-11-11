package com.hyrrapp.modules.billing.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.billing.dto.PlanDefinitionDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class SubscriptionCacheServiceImpl implements SubscriptionCacheService {

    private final SubscriptionCacheKeyGenerator keyGenerator;
    private final CacheGenerationRepository generationRepository;
    private final CacheInvalidationAuditRepository invalidationAuditRepository;
    private final CacheService cacheService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    // Resilient In-Memory Fallback Cache when Redis is unavailable or disabled
    private final Map<String, CacheEntryWrapper<String>> localCache = new ConcurrentHashMap<>();
    private final Map<String, Long> localExpiry = new ConcurrentHashMap<>();
    private final Map<CacheCategory, AtomicLong> localGenerations = new ConcurrentHashMap<>();

    // Real-time telemetry counters
    private final AtomicLong cacheHitCount = new AtomicLong(0);
    private final AtomicLong cacheMissCount = new AtomicLong(0);
    private final AtomicLong cacheFallbackCount = new AtomicLong(0);
    private final AtomicLong invalidationCount = new AtomicLong(0);
    private final AtomicLong staleWritesSuppressedCount = new AtomicLong(0);
    private final AtomicLong redisErrorCount = new AtomicLong(0);

    public SubscriptionCacheServiceImpl(SubscriptionCacheKeyGenerator keyGenerator,
                                       CacheGenerationRepository generationRepository,
                                       CacheInvalidationAuditRepository invalidationAuditRepository,
                                       ObjectProvider<CacheService> cacheServiceProvider,
                                       ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
                                       ObjectMapper objectMapper) {
        this.keyGenerator = keyGenerator;
        this.generationRepository = generationRepository;
        this.invalidationAuditRepository = invalidationAuditRepository;
        this.cacheService = cacheServiceProvider.getIfAvailable();
        this.stringRedisTemplate = stringRedisTemplateProvider.getIfAvailable();
        this.objectMapper = (objectMapper != null) ? objectMapper.copy() : new ObjectMapper();

        // Initialize local generations
        for (CacheCategory cat : CacheCategory.values()) {
            localGenerations.put(cat, new AtomicLong(1L));
        }
        log.info("Initialized SubscriptionCacheServiceImpl with stale-write protection and multi-instance generation tracking.");
    }

    @Override
    public long getGeneration(CacheCategory category) {
        if (category == null) return 1L;
        String genKey = keyGenerator.getGenerationTokenKey(category);

        if (isRedisAvailable()) {
            try {
                String val = stringRedisTemplate.opsForValue().get(genKey);
                if (val != null) {
                    return Long.parseLong(val);
                }
            } catch (Exception ex) {
                redisErrorCount.incrementAndGet();
                cacheFallbackCount.incrementAndGet();
                log.warn("Failed to get generation token from Redis for category {}: {}", category, ex.getMessage());
            }
        }

        // Fallback: check in-memory generation token
        return localGenerations.computeIfAbsent(category, k -> new AtomicLong(1L)).get();
    }

    @Override
    @Transactional
    public long bumpGeneration(CacheCategory category, String reason, String actor) {
        if (category == null) return 1L;
        String genKey = keyGenerator.getGenerationTokenKey(category);
        long newGen = 1L;

        if (isRedisAvailable()) {
            try {
                Long bumped = stringRedisTemplate.opsForValue().increment(genKey);
                if (bumped != null) {
                    newGen = bumped;
                }
            } catch (Exception ex) {
                redisErrorCount.incrementAndGet();
                log.warn("Failed to bump Redis generation token for {}: {}", category, ex.getMessage());
                newGen = localGenerations.computeIfAbsent(category, k -> new AtomicLong(1L)).incrementAndGet();
            }
        } else {
            newGen = localGenerations.computeIfAbsent(category, k -> new AtomicLong(1L)).incrementAndGet();
        }

        localGenerations.put(category, new AtomicLong(newGen));

        // Persist authoritative generation in PostgreSQL
        try {
            CacheGenerationEntity entity = generationRepository.findByCacheCategory(category)
                    .orElseGet(() -> CacheGenerationEntity.builder()
                            .cacheCategory(category)
                            .currentGeneration(1L)
                            .build());
            entity.setCurrentGeneration(newGen);
            entity.setLastInvalidatedAt(LocalDateTime.now());
            entity.setInvalidatedBy(actor != null ? actor : "system");
            entity.setInvalidationReason(reason != null ? reason : "Operational cache bump");
            generationRepository.save(entity);
        } catch (Exception ex) {
            log.error("Failed to persist cache generation entity in DB for category {}: {}", category, ex.getMessage());
        }

        return newGen;
    }

    @Override
    public Optional<List<PlanDefinitionDto>> getPublishedCatalog(String audience) {
        String key = keyGenerator.getPublishedCatalogKey(audience);
        long currentGen = getGeneration(CacheCategory.PLAN_CATALOG);

        CacheEntryWrapper<String> wrapper = readEntry(key);
        if (wrapper != null) {
            if (wrapper.isValidForGeneration(currentGen)) {
                try {
                    List<PlanDefinitionDto> dtos = objectMapper.readValue(wrapper.getPayload(),
                            new TypeReference<List<PlanDefinitionDto>>() {});
                    cacheHitCount.incrementAndGet();
                    log.debug("Cache hit for published plan catalog [key={}, gen={}]", key, currentGen);
                    return Optional.of(dtos);
                } catch (Exception ex) {
                    log.warn("Deserialization failure for published plan catalog [key={}]: {}", key, ex.getMessage());
                }
            } else {
                log.debug("Cache entry generation {} superseded by current generation {} for [key={}]",
                        wrapper.getGenerationToken(), currentGen, key);
            }
        }

        cacheMissCount.incrementAndGet();
        return Optional.empty();
    }

    @Override
    public void putPublishedCatalog(String audience, List<PlanDefinitionDto> catalog, long generationToken) {
        if (catalog == null) return;
        long currentGen = getGeneration(CacheCategory.PLAN_CATALOG);

        // Stale-write race protection: check if generation bumped during database fetch
        if (generationToken != currentGen) {
            staleWritesSuppressedCount.incrementAndGet();
            log.warn("STALE-WRITE SUPPRESSED for published catalog [audience={}]: Read generation was {}, but current is {}",
                    audience, generationToken, currentGen);
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(catalog);
            CacheEntryWrapper<String> wrapper = CacheEntryWrapper.<String>builder()
                    .payload(json)
                    .generationToken(generationToken)
                    .version(1L)
                    .createdAtEpochMs(System.currentTimeMillis())
                    .build();

            String key = keyGenerator.getPublishedCatalogKey(audience);
            writeEntry(key, wrapper, CacheCategory.PLAN_CATALOG.getDefaultTtlSeconds());
            log.debug("Cached published plan catalog [key={}, gen={}]", key, generationToken);
        } catch (Exception ex) {
            log.warn("Failed to serialize published plan catalog for caching: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void invalidateCatalog(String reason, String actor) {
        long newGen = bumpGeneration(CacheCategory.PLAN_CATALOG, reason, actor);
        String pattern = CacheCategory.PLAN_CATALOG.getKeyPrefix() + ":*";

        evictKeysByPattern(pattern);
        invalidationCount.incrementAndGet();
        recordAudit(CacheCategory.PLAN_CATALOG, pattern, newGen, reason, actor);
        log.info("Invalidated subscription plan catalog cache. New generation: {}, Reason: {}", newGen, reason);
    }

    @Override
    public Optional<CachedPriceDto> getPlanPrice(Long planVersionId, String currency) {
        if (planVersionId == null) return Optional.empty();
        String key = keyGenerator.getPlanPriceKey(planVersionId, currency);
        long currentGen = getGeneration(CacheCategory.PLAN_PRICING);

        CacheEntryWrapper<String> wrapper = readEntry(key);
        if (wrapper != null && wrapper.isValidForGeneration(currentGen)) {
            try {
                CachedPriceDto dto = objectMapper.readValue(wrapper.getPayload(), CachedPriceDto.class);
                cacheHitCount.incrementAndGet();
                return Optional.of(dto);
            } catch (Exception ex) {
                log.warn("Failed to deserialize CachedPriceDto for key {}: {}", key, ex.getMessage());
            }
        }

        cacheMissCount.incrementAndGet();
        return Optional.empty();
    }

    @Override
    public void putPlanPrice(Long planVersionId, String currency, CachedPriceDto price, long generationToken) {
        if (planVersionId == null || price == null) return;
        long currentGen = getGeneration(CacheCategory.PLAN_PRICING);

        if (generationToken != currentGen) {
            staleWritesSuppressedCount.incrementAndGet();
            log.warn("STALE-WRITE SUPPRESSED for plan price [versionId={}]: Read gen={}, Current gen={}",
                    planVersionId, generationToken, currentGen);
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(price);
            CacheEntryWrapper<String> wrapper = CacheEntryWrapper.<String>builder()
                    .payload(json)
                    .generationToken(generationToken)
                    .version(1L)
                    .createdAtEpochMs(System.currentTimeMillis())
                    .build();

            String key = keyGenerator.getPlanPriceKey(planVersionId, currency);
            writeEntry(key, wrapper, CacheCategory.PLAN_PRICING.getDefaultTtlSeconds());
        } catch (Exception ex) {
            log.warn("Failed to serialize CachedPriceDto: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void invalidatePlanPrice(Long planVersionId, String currency, String reason, String actor) {
        long newGen = bumpGeneration(CacheCategory.PLAN_PRICING, reason, actor);
        String keyPattern = (planVersionId != null)
                ? keyGenerator.getPlanPriceKey(planVersionId, currency != null ? currency : "*")
                : CacheCategory.PLAN_PRICING.getKeyPrefix() + ":*";

        evictKeysByPattern(keyPattern);
        invalidationCount.incrementAndGet();
        recordAudit(CacheCategory.PLAN_PRICING, keyPattern, newGen, reason, actor);
        log.info("Invalidated plan pricing cache for pattern {}. New generation: {}", keyPattern, newGen);
    }

    @Override
    public Optional<CachedSubscriptionSummaryDto> getSubscriptionSummary(Long subscriptionId, Long accountId) {
        if (subscriptionId == null) return Optional.empty();
        String key = keyGenerator.getSubscriptionSummaryKey(subscriptionId);
        long currentGen = getGeneration(CacheCategory.SUBSCRIPTION_SUMMARY);

        CacheEntryWrapper<String> wrapper = readEntry(key);
        if (wrapper != null && wrapper.isValidForGeneration(currentGen)) {
            try {
                CachedSubscriptionSummaryDto dto = objectMapper.readValue(wrapper.getPayload(), CachedSubscriptionSummaryDto.class);
                // Tenant isolation guard: verify caller account ID matches cached account ID
                if (accountId != null && dto.getBillingAccountId() != null && !accountId.equals(dto.getBillingAccountId())) {
                    log.error("TENANT ISOLATION BREACH PREVENTED: Account {} attempted to access subscription {} belonging to Account {}",
                            accountId, subscriptionId, dto.getBillingAccountId());
                    return Optional.empty();
                }
                cacheHitCount.incrementAndGet();
                return Optional.of(dto);
            } catch (Exception ex) {
                log.warn("Failed to deserialize CachedSubscriptionSummaryDto: {}", ex.getMessage());
            }
        }

        cacheMissCount.incrementAndGet();
        return Optional.empty();
    }

    @Override
    public void putSubscriptionSummary(Long subscriptionId, Long accountId, CachedSubscriptionSummaryDto summary, long generationToken) {
        if (subscriptionId == null || summary == null) return;
        long currentGen = getGeneration(CacheCategory.SUBSCRIPTION_SUMMARY);

        if (generationToken != currentGen) {
            staleWritesSuppressedCount.incrementAndGet();
            log.warn("STALE-WRITE SUPPRESSED for subscription summary [subId={}]: Read gen={}, Current gen={}",
                    subscriptionId, generationToken, currentGen);
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(summary);
            CacheEntryWrapper<String> wrapper = CacheEntryWrapper.<String>builder()
                    .payload(json)
                    .generationToken(generationToken)
                    .version(1L)
                    .createdAtEpochMs(System.currentTimeMillis())
                    .build();

            String key = keyGenerator.getSubscriptionSummaryKey(subscriptionId);
            writeEntry(key, wrapper, CacheCategory.SUBSCRIPTION_SUMMARY.getDefaultTtlSeconds());
        } catch (Exception ex) {
            log.warn("Failed to serialize CachedSubscriptionSummaryDto: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void invalidateSubscription(Long subscriptionId, Long accountId, String reason, String actor) {
        long newGen = bumpGeneration(CacheCategory.SUBSCRIPTION_SUMMARY, reason, actor);
        String key = (subscriptionId != null)
                ? keyGenerator.getSubscriptionSummaryKey(subscriptionId)
                : CacheCategory.SUBSCRIPTION_SUMMARY.getKeyPrefix() + ":*";

        evictKeysByPattern(key);
        invalidationCount.incrementAndGet();
        recordAudit(CacheCategory.SUBSCRIPTION_SUMMARY, key, newGen, reason, actor);
        log.info("Invalidated subscription summary for [subId={}, accId={}]. Reason: {}", subscriptionId, accountId, reason);
    }

    @Override
    public Optional<Boolean> getEntitlement(Long accountId, String featureKey) {
        if (accountId == null || featureKey == null) return Optional.empty();
        String key = keyGenerator.getEntitlementKey(accountId, featureKey);
        long currentGen = getGeneration(CacheCategory.ENTITLEMENTS);

        CacheEntryWrapper<String> wrapper = readEntry(key);
        if (wrapper != null && wrapper.isValidForGeneration(currentGen)) {
            try {
                Boolean allowed = Boolean.parseBoolean(wrapper.getPayload());
                cacheHitCount.incrementAndGet();
                return Optional.of(allowed);
            } catch (Exception ex) {
                log.warn("Failed to parse cached entitlement: {}", ex.getMessage());
            }
        }

        cacheMissCount.incrementAndGet();
        return Optional.empty();
    }

    @Override
    public void putEntitlement(Long accountId, String featureKey, Boolean allowed, long generationToken) {
        if (accountId == null || featureKey == null || allowed == null) return;
        long currentGen = getGeneration(CacheCategory.ENTITLEMENTS);

        if (generationToken != currentGen) {
            staleWritesSuppressedCount.incrementAndGet();
            log.warn("STALE-WRITE SUPPRESSED for entitlement [acc={}, feat={}]: Read gen={}, Current gen={}",
                    accountId, featureKey, generationToken, currentGen);
            return;
        }

        CacheEntryWrapper<String> wrapper = CacheEntryWrapper.<String>builder()
                .payload(String.valueOf(allowed))
                .generationToken(generationToken)
                .version(1L)
                .createdAtEpochMs(System.currentTimeMillis())
                .build();

        String key = keyGenerator.getEntitlementKey(accountId, featureKey);
        writeEntry(key, wrapper, CacheCategory.ENTITLEMENTS.getDefaultTtlSeconds());
    }

    @Override
    @Transactional
    public void invalidateEntitlements(Long accountId, String reason, String actor) {
        long newGen = bumpGeneration(CacheCategory.ENTITLEMENTS, reason, actor);
        String pattern = (accountId != null)
                ? CacheCategory.ENTITLEMENTS.getKeyPrefix() + ":" + accountId + ":*"
                : CacheCategory.ENTITLEMENTS.getKeyPrefix() + ":*";

        boolean redisAvailable = isRedisAvailable();
        boolean keysEvicted = evictKeysByPattern(pattern);
        boolean invalidated = redisAvailable && keysEvicted;
        invalidationCount.incrementAndGet();
        recordAudit(CacheCategory.ENTITLEMENTS, pattern, newGen, reason, actor,
                invalidated ? "COMPLETED" : "FAILED",
                invalidated ? null : "Redis invalidation was unavailable or failed; retry is pending.");
        if (invalidated) {
            log.info("Invalidated entitlement cache for account {} pattern {}. New gen: {}", accountId, pattern, newGen);
        } else {
            log.error("Entitlement cache invalidation failed for account {} pattern {}; durable retry is pending.", accountId, pattern);
        }
    }

    @Override
    @Transactional
    public int retryFailedInvalidations(int maxRetries, int batchSize) {
        if (maxRetries <= 0 || batchSize <= 0 || !isRedisAvailable()) return 0;
        List<CacheInvalidationAuditEntity> retryable = invalidationAuditRepository
                .findByStatusAndRetryCountLessThanOrderByCreatedAtAsc("FAILED", maxRetries,
                        PageRequest.of(0, Math.min(batchSize, 500)))
                .getContent();
        int completed = 0;
        for (CacheInvalidationAuditEntity event : retryable) {
            event.setRetryCount(event.getRetryCount() + 1);
            long generation = bumpGeneration(event.getCacheCategory(), event.getReason(), event.getTriggeredBy());
            if (isRedisAvailable() && evictKeysByPattern(event.getCacheKeyPattern())) {
                event.setGenerationToken(generation);
                event.setStatus("COMPLETED");
                event.setCompletedAt(LocalDateTime.now());
                event.setErrorMessage(null);
                completed++;
            } else {
                event.setStatus("FAILED");
                event.setErrorMessage("Retry " + event.getRetryCount() + " failed; Redis invalidation remains unavailable.");
            }
            invalidationAuditRepository.save(event);
        }
        return completed;
    }

    @Override
    @Transactional
    public void invalidateCategory(CacheCategory category, String reason, String actor) {
        if (category == null) return;
        long newGen = bumpGeneration(category, reason, actor);
        String pattern = category.getKeyPrefix() + ":*";

        evictKeysByPattern(pattern);
        invalidationCount.incrementAndGet();
        recordAudit(category, pattern, newGen, reason, actor);
        log.info("Invalidated entire cache category {}. New gen: {}, Reason: {}", category, newGen, reason);
    }

    @Override
    public CacheMetricsDto getMetrics() {
        long hits = cacheHitCount.get();
        long misses = cacheMissCount.get();
        long total = hits + misses;
        double ratio = (total > 0) ? ((double) hits / total) * 100.0 : 0.0;

        Map<String, Long> generations = new HashMap<>();
        for (CacheCategory cat : CacheCategory.values()) {
            generations.put(cat.name(), getGeneration(cat));
        }

        long pending = 0;
        try {
            pending = invalidationAuditRepository.countByStatus("PENDING");
        } catch (Exception ignored) {}

        return CacheMetricsDto.builder()
                .redisAvailable(isRedisAvailable())
                .cacheHitCount(hits)
                .cacheMissCount(misses)
                .hitRatio(Math.round(ratio * 100.0) / 100.0)
                .cacheFallbackCount(cacheFallbackCount.get())
                .invalidationCount(invalidationCount.get())
                .staleWritesSuppressedCount(staleWritesSuppressedCount.get())
                .redisErrorCount(redisErrorCount.get())
                .currentGenerations(generations)
                .pendingInvalidationsCount(pending)
                .sampledAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<CachePolicy> getPolicies() {
        List<CachePolicy> policies = new ArrayList<>();
        policies.add(CachePolicy.builder()
                .category(CacheCategory.PLAN_CATALOG)
                .keyPrefix(CacheCategory.PLAN_CATALOG.getKeyPrefix())
                .ttlSeconds(CacheCategory.PLAN_CATALOG.getDefaultTtlSeconds())
                .staleWriteProtected(true)
                .failoverToAuthoritative(true)
                .tenantScoped(false)
                .invalidationTrigger("Plan version publication, retirement, or commercial term update")
                .consistencyRequirement("Bounded staleness with generation token invalidation")
                .purpose("Public plan catalog and comparison pricing display")
                .build());

        policies.add(CachePolicy.builder()
                .category(CacheCategory.PLAN_PRICING)
                .keyPrefix(CacheCategory.PLAN_PRICING.getKeyPrefix())
                .ttlSeconds(CacheCategory.PLAN_PRICING.getDefaultTtlSeconds())
                .staleWriteProtected(true)
                .failoverToAuthoritative(true)
                .tenantScoped(false)
                .invalidationTrigger("Price schedule activation or plan version price update")
                .consistencyRequirement("Display cache only; checkout uses authoritative pricing")
                .purpose("Fast currency-converted price displays")
                .build());

        policies.add(CachePolicy.builder()
                .category(CacheCategory.SUBSCRIPTION_SUMMARY)
                .keyPrefix(CacheCategory.SUBSCRIPTION_SUMMARY.getKeyPrefix())
                .ttlSeconds(CacheCategory.SUBSCRIPTION_SUMMARY.getDefaultTtlSeconds())
                .staleWriteProtected(true)
                .failoverToAuthoritative(true)
                .tenantScoped(true)
                .invalidationTrigger("Subscription activation, renewal, upgrade, downgrade, cancellation")
                .consistencyRequirement("Strict tenant ownership; short TTL")
                .purpose("Customer portal active subscription tier and billing cycle boundaries")
                .build());

        policies.add(CachePolicy.builder()
                .category(CacheCategory.ENTITLEMENTS)
                .keyPrefix(CacheCategory.ENTITLEMENTS.getKeyPrefix())
                .ttlSeconds(CacheCategory.ENTITLEMENTS.getDefaultTtlSeconds())
                .staleWriteProtected(true)
                .failoverToAuthoritative(true)
                .tenantScoped(true)
                .invalidationTrigger("Override creation/revocation, plan change, enterprise contract update")
                .consistencyRequirement("Immediate invalidation; fallback to canonical EntitlementService")
                .purpose("Sub-millisecond authorization check for feature capabilities")
                .build());

        policies.add(CachePolicy.builder()
                .category(CacheCategory.ORGANIZATION_BILLING)
                .keyPrefix(CacheCategory.ORGANIZATION_BILLING.getKeyPrefix())
                .ttlSeconds(CacheCategory.ORGANIZATION_BILLING.getDefaultTtlSeconds())
                .staleWriteProtected(true)
                .failoverToAuthoritative(true)
                .tenantScoped(true)
                .invalidationTrigger("Organization seat allocation, member additions/removals")
                .consistencyRequirement("Strict tenant isolation")
                .purpose("Organization profile and seat license allocation")
                .build());

        return policies;
    }

    @Override
    public boolean isRedisAvailable() {
        if (cacheService != null && cacheService.isAvailable()) {
            return true;
        }
        if (stringRedisTemplate != null) {
            try {
                String ping = stringRedisTemplate.getConnectionFactory().getConnection().ping();
                return "PONG".equalsIgnoreCase(ping);
            } catch (Exception ex) {
                return false;
            }
        }
        return false;
    }

    @Override
    public void resetMetrics() {
        cacheHitCount.set(0);
        cacheMissCount.set(0);
        cacheFallbackCount.set(0);
        invalidationCount.set(0);
        staleWritesSuppressedCount.set(0);
        redisErrorCount.set(0);
    }

    // --- Internal Helpers ---

    private CacheEntryWrapper<String> readEntry(String key) {
        if (isRedisAvailable()) {
            try {
                String raw = stringRedisTemplate.opsForValue().get(key);
                if (raw != null) {
                    return objectMapper.readValue(raw, new TypeReference<CacheEntryWrapper<String>>() {});
                }
            } catch (Exception ex) {
                redisErrorCount.incrementAndGet();
                cacheFallbackCount.incrementAndGet();
                log.warn("Redis GET error on key [{}]: {}. Falling back to in-memory cache.", key, ex.getMessage());
            }
        }

        // Local in-memory fallback
        Long exp = localExpiry.get(key);
        if (exp != null && exp > System.currentTimeMillis()) {
            return localCache.get(key);
        } else if (exp != null) {
            localCache.remove(key);
            localExpiry.remove(key);
        }
        return null;
    }

    private void writeEntry(String key, CacheEntryWrapper<String> wrapper, long ttlSeconds) {
        String json;
        try {
            json = objectMapper.writeValueAsString(wrapper);
        } catch (Exception ex) {
            log.warn("Failed to serialize CacheEntryWrapper: {}", ex.getMessage());
            return;
        }

        if (isRedisAvailable()) {
            try {
                stringRedisTemplate.opsForValue().set(key, json, java.time.Duration.ofSeconds(ttlSeconds));
            } catch (Exception ex) {
                redisErrorCount.incrementAndGet();
                cacheFallbackCount.incrementAndGet();
                log.warn("Redis SET error on key [{}]: {}. Writing to in-memory fallback.", key, ex.getMessage());
                localCache.put(key, wrapper);
                localExpiry.put(key, System.currentTimeMillis() + (ttlSeconds * 1000));
            }
        } else {
            localCache.put(key, wrapper);
            localExpiry.put(key, System.currentTimeMillis() + (ttlSeconds * 1000));
        }
    }

    private boolean evictKeysByPattern(String pattern) {
        boolean redisAvailable = isRedisAvailable();
        boolean success = redisAvailable;
        if (redisAvailable) {
            try {
                int batchSize = 500;
                long deletedCount = 0;
                ScanOptions options = ScanOptions.scanOptions().match(pattern).count(batchSize).build();
                try (Cursor<String> cursor = stringRedisTemplate.scan(options)) {
                    List<String> batch = new ArrayList<>(batchSize);
                    while (cursor.hasNext()) {
                        batch.add(cursor.next());
                        if (batch.size() >= batchSize) {
                            deletedCount += deleteRedisKeyBatch(batch);
                            batch.clear();
                        }
                    }
                    if (!batch.isEmpty()) {
                        deletedCount += deleteRedisKeyBatch(batch);
                    }
                }
                log.debug("Evicted {} keys matching pattern '{}' from Redis using bounded SCAN batches", deletedCount, pattern);
            } catch (Exception ex) {
                redisErrorCount.incrementAndGet();
                log.warn("Failed to evict keys matching pattern '{}' from Redis: {}", pattern, ex.getMessage());
                success = false;
            }
        }

        // Evict from local in-memory fallback
        String prefix = pattern.replace("*", "");
        localCache.keySet().removeIf(k -> k.startsWith(prefix));
        localExpiry.keySet().removeIf(k -> k.startsWith(prefix));
        return success;
    }

    private long deleteRedisKeyBatch(List<String> keys) {
        try {
            Long deleted = stringRedisTemplate.unlink(keys);
            if (deleted != null) return deleted;
        } catch (Exception unlinkFailure) {
            log.debug("Redis UNLINK unavailable for cache invalidation batch; falling back to DELETE.", unlinkFailure);
        }
        Long deleted = stringRedisTemplate.delete(keys);
        if (deleted == null) {
            throw new IllegalStateException("Redis returned no result while deleting an entitlement cache batch");
        }
        return deleted;
    }

    private void recordAudit(CacheCategory category, String keyPattern, long generationToken, String reason, String actor) {
        recordAudit(category, keyPattern, generationToken, reason, actor, "COMPLETED", null);
    }

    private void recordAudit(CacheCategory category, String keyPattern, long generationToken, String reason,
                             String actor, String status, String errorMessage) {
        try {
            CacheInvalidationAuditEntity audit = CacheInvalidationAuditEntity.builder()
                    .invalidationId(UUID.randomUUID().toString())
                    .cacheCategory(category)
                    .cacheKeyPattern(keyPattern)
                    .generationToken(generationToken)
                    .reason(reason != null ? reason : "Domain event triggered invalidation")
                    .status(status)
                    .retryCount(0)
                    .errorMessage(errorMessage)
                    .triggeredBy(actor != null ? actor : "system")
                    .createdAt(LocalDateTime.now())
                    .completedAt("COMPLETED".equals(status) ? LocalDateTime.now() : null)
                    .build();
            invalidationAuditRepository.save(audit);
        } catch (Exception ex) {
            log.error("Failed to record cache invalidation audit record: {}", ex.getMessage());
        }
    }
}
