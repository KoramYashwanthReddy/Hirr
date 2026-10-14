package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagCompanyOverride;
import com.hyrrapp.modules.featureflag.service.CompanyOverrideCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class CompanyOverrideCacheServiceImpl implements CompanyOverrideCacheService {

    private final Map<String, CachedEntry> cache = new ConcurrentHashMap<>();

    private record CachedEntry(Optional<FeatureFlagCompanyOverride> override, Instant cachedAt) {}

    @Override
    public Optional<FeatureFlagCompanyOverride> get(Long companyId, Long featureFlagId, Long environmentId) {
        if (companyId == null || featureFlagId == null) {
            return Optional.empty();
        }
        String key = buildKey(companyId, featureFlagId, environmentId);
        CachedEntry entry = cache.get(key);
        if (entry == null) {
            return null; // cache miss
        }

        // Check if override in cache has expired in real-time
        if (entry.override().isPresent()) {
            FeatureFlagCompanyOverride override = entry.override().get();
            if (!override.isCurrentlyEffective(Instant.now())) {
                log.debug("Cached company override {} has expired; evicting key {}", override.getId(), key);
                cache.remove(key);
                return Optional.empty();
            }
        }
        return entry.override();
    }

    @Override
    public void put(Long companyId, Long featureFlagId, Long environmentId, Optional<FeatureFlagCompanyOverride> override) {
        if (companyId == null || featureFlagId == null) {
            return;
        }
        String key = buildKey(companyId, featureFlagId, environmentId);
        cache.put(key, new CachedEntry(override, Instant.now()));
    }

    @Override
    public void evict(Long companyId, Long featureFlagId, Long environmentId) {
        if (companyId == null || featureFlagId == null) {
            return;
        }
        String specificKey = buildKey(companyId, featureFlagId, environmentId);
        String globalKey = buildKey(companyId, featureFlagId, null);
        cache.remove(specificKey);
        cache.remove(globalKey);
        log.debug("Evicted company override cache for keys: {} and {}", specificKey, globalKey);
    }

    @Override
    public void evictCompany(Long companyId) {
        if (companyId == null) {
            return;
        }
        String prefix = companyId + ":";
        cache.keySet().removeIf(k -> k.startsWith(prefix));
        log.debug("Evicted all override cache entries for company {}", companyId);
    }

    @Override
    public void clear() {
        cache.clear();
        log.debug("Cleared company override cache");
    }

    private String buildKey(Long companyId, Long featureFlagId, Long environmentId) {
        return companyId + ":" + featureFlagId + ":" + (environmentId != null ? environmentId : "ALL");
    }
}
