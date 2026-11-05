package com.hyrrapp.search.governance.config;

import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Enterprise service coordinating HUSP search configuration cataloging, pre-activation validation,
 * atomic versioned activation, controlled rollback, and cache consistency (Module 57).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchConfigurationGovernanceService {

    private final SearchRankingConfigurationService rankingConfigService;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;

    private final AtomicLong versionSequence = new AtomicLong(1);
    private final AtomicReference<SearchCentralizedConfigSnapshot> currentSnapshotRef = new AtomicReference<>();
    private final List<SearchConfigVersionRecord> versionHistory = new CopyOnWriteArrayList<>();

    @PostConstruct
    public void initialize() {
        Map<String, Boolean> initialFlags = rankingConfigService != null
                ? new LinkedHashMap<>(rankingConfigService.getFeatureFlags())
                : new LinkedHashMap<>();

        Map<String, Object> initialWeights = new LinkedHashMap<>();
        initialWeights.put("candidateProfileScoreWeight", 0.40);
        initialWeights.put("jobRequisitionScoreWeight", 0.50);
        initialWeights.put("companyProfileScoreWeight", 0.35);

        SearchCentralizedConfigSnapshot baseline = SearchCentralizedConfigSnapshot.builder()
                .version(1L)
                .activatedAt(LocalDateTime.now())
                .activatedBy("SYSTEM_INITIALIZATION")
                .activationReason("Initial baseline configuration bootstrap")
                .defaultPageSize(20)
                .maxPageSize(50)
                .maxQueryLength(200)
                .maxResultWindow(10_000)
                .maxConcurrentSearches(100)
                .searchTimeoutMs(2000L)
                .maxRetryAttempts(3)
                .activeFeatureFlags(initialFlags)
                .relevanceWeightsSummary(initialWeights)
                .build();

        currentSnapshotRef.set(baseline);
        versionHistory.add(SearchConfigVersionRecord.builder()
                .version(1L)
                .timestamp(LocalDateTime.now())
                .actorEmail("system@hyrrapp.internal")
                .changeReason("System startup baseline")
                .changeSummary("Initial baseline snapshot")
                .snapshot(baseline)
                .build());

        log.info("Initialized HUSP Search Configuration Governance (baseline version=1)");
    }

    /**
     * Retrieves the comprehensive canonical search configuration catalog.
     */
    public List<SearchConfigItemDto> getCatalog() {
        SearchCentralizedConfigSnapshot current = getActiveSnapshot();

        return List.of(
                SearchConfigItemDto.builder()
                        .key("search.query.default-page-size")
                        .domain(SearchConfigDomain.QUERY_EXECUTION)
                        .description("Default number of search result items returned per page")
                        .dataType("Integer")
                        .defaultValue(20)
                        .currentValue(current.getDefaultPageSize())
                        .runtimeModifiable(true)
                        .validationRule("1 <= value <= maxPageSize")
                        .securityClassification("PUBLIC")
                        .build(),
                SearchConfigItemDto.builder()
                        .key("search.query.max-page-size")
                        .domain(SearchConfigDomain.QUERY_EXECUTION)
                        .description("Maximum permitted page size per search query")
                        .dataType("Integer")
                        .defaultValue(50)
                        .currentValue(current.getMaxPageSize())
                        .runtimeModifiable(true)
                        .validationRule("10 <= value <= 100")
                        .securityClassification("PUBLIC")
                        .build(),
                SearchConfigItemDto.builder()
                        .key("search.query.max-query-length")
                        .domain(SearchConfigDomain.QUERY_EXECUTION)
                        .description("Maximum allowed length of incoming search query string in characters")
                        .dataType("Integer")
                        .defaultValue(200)
                        .currentValue(current.getMaxQueryLength())
                        .runtimeModifiable(true)
                        .validationRule("20 <= value <= 500")
                        .securityClassification("PUBLIC")
                        .build(),
                SearchConfigItemDto.builder()
                        .key("search.capacity.max-concurrent-searches")
                        .domain(SearchConfigDomain.RELIABILITY_CAPACITY)
                        .description("Maximum concurrent search queries permitted across bulkhead governor")
                        .dataType("Integer")
                        .defaultValue(100)
                        .currentValue(current.getMaxConcurrentSearches())
                        .runtimeModifiable(true)
                        .validationRule("5 <= value <= 500")
                        .securityClassification("ADMIN_ONLY")
                        .build(),
                SearchConfigItemDto.builder()
                        .key("search.reliability.timeout-ms")
                        .domain(SearchConfigDomain.RELIABILITY_CAPACITY)
                        .description("Search retrieval execution timeout in milliseconds")
                        .dataType("Long")
                        .defaultValue(2000L)
                        .currentValue(current.getSearchTimeoutMs())
                        .runtimeModifiable(true)
                        .validationRule("100 <= value <= 30000")
                        .securityClassification("ADMIN_ONLY")
                        .build(),
                SearchConfigItemDto.builder()
                        .key("search.feature.candidate-ranking-enabled")
                        .domain(SearchConfigDomain.FEATURE_FLAGS)
                        .description("Enables relevance scoring for candidate profile search")
                        .dataType("Boolean")
                        .defaultValue(true)
                        .currentValue(current.getActiveFeatureFlags().getOrDefault("candidate-ranking-enabled", true))
                        .runtimeModifiable(true)
                        .validationRule("Boolean true/false")
                        .securityClassification("ADMIN_ONLY")
                        .build(),
                SearchConfigItemDto.builder()
                        .key("search.relevance.candidate-weight")
                        .domain(SearchConfigDomain.RELEVANCE_RANKING)
                        .description("Baseline ranking weight for candidate profile relevance")
                        .dataType("Double")
                        .defaultValue(0.40)
                        .currentValue(current.getRelevanceWeightsSummary().getOrDefault("candidateProfileScoreWeight", 0.40))
                        .runtimeModifiable(true)
                        .validationRule("0.0 <= value <= 10.0 and finite")
                        .securityClassification("ADMIN_ONLY")
                        .build()
        );
    }

    /**
     * Retrieves the current active centralized configuration snapshot.
     */
    public SearchCentralizedConfigSnapshot getActiveSnapshot() {
        SearchCentralizedConfigSnapshot snapshot = currentSnapshotRef.get();
        if (snapshot == null) {
            initialize();
            return currentSnapshotRef.get();
        }
        return snapshot;
    }

    /**
     * Validates a proposed configuration update without activating it.
     */
    public SearchConfigValidationResult validateConfiguration(UpdateSearchConfigRequest request) {
        if (request == null) {
            return SearchConfigValidationResult.failure(List.of("Update request cannot be null"), "SearchConfigurationValidator");
        }

        List<String> errors = new ArrayList<>();

        if (request.getDefaultPageSize() != null) {
            int d = request.getDefaultPageSize();
            if (d < 1 || d > 50) {
                errors.add("defaultPageSize must be between 1 and 50 (received: " + d + ")");
            }
        }

        if (request.getMaxPageSize() != null) {
            int m = request.getMaxPageSize();
            if (m < 10 || m > 100) {
                errors.add("maxPageSize must be between 10 and 100 (received: " + m + ")");
            }
        }

        int effectiveDefault = request.getDefaultPageSize() != null ? request.getDefaultPageSize() : getActiveSnapshot().getDefaultPageSize();
        int effectiveMax = request.getMaxPageSize() != null ? request.getMaxPageSize() : getActiveSnapshot().getMaxPageSize();
        if (effectiveDefault > effectiveMax) {
            errors.add("defaultPageSize (" + effectiveDefault + ") cannot exceed maxPageSize (" + effectiveMax + ")");
        }

        if (request.getMaxQueryLength() != null) {
            int ql = request.getMaxQueryLength();
            if (ql < 20 || ql > 500) {
                errors.add("maxQueryLength must be between 20 and 500 characters (received: " + ql + ")");
            }
        }

        if (request.getMaxConcurrentSearches() != null) {
            int c = request.getMaxConcurrentSearches();
            if (c < 5 || c > 500) {
                errors.add("maxConcurrentSearches must be between 5 and 500 (received: " + c + ")");
            }
        }

        if (request.getSearchTimeoutMs() != null) {
            long t = request.getSearchTimeoutMs();
            if (t < 100L || t > 30_000L) {
                errors.add("searchTimeoutMs must be between 100ms and 30,000ms (received: " + t + ")");
            }
        }

        if (request.getMaxRetryAttempts() != null) {
            int r = request.getMaxRetryAttempts();
            if (r < 0 || r > 5) {
                errors.add("maxRetryAttempts must be between 0 and 5 (received: " + r + ")");
            }
        }

        if (request.getRelevanceWeightUpdates() != null) {
            for (Map.Entry<String, Double> entry : request.getRelevanceWeightUpdates().entrySet()) {
                Double w = entry.getValue();
                if (w == null || !Double.isFinite(w) || w < 0.0 || w > 10.0) {
                    errors.add("Relevance weight '" + entry.getKey() + "' must be a finite number between 0.0 and 10.0");
                }
            }
        }

        if (!errors.isEmpty()) {
            return SearchConfigValidationResult.failure(errors, "SearchConfigurationValidator");
        }

        return SearchConfigValidationResult.success("SearchConfigurationValidator");
    }

    /**
     * Atomically validates, activates, versions, and records a configuration update.
     */
    public SearchCentralizedConfigSnapshot updateConfiguration(UpdateSearchConfigRequest request, String actorEmail) {
        SearchConfigValidationResult validation = validateConfiguration(request);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Invalid configuration update: " + String.join("; ", validation.getValidationErrors()));
        }

        SearchCentralizedConfigSnapshot current = getActiveSnapshot();
        long newVersion = versionSequence.incrementAndGet();

        Map<String, Boolean> updatedFlags = new LinkedHashMap<>(current.getActiveFeatureFlags());
        if (request.getFeatureFlagUpdates() != null) {
            updatedFlags.putAll(request.getFeatureFlagUpdates());
        }

        Map<String, Object> updatedWeights = new LinkedHashMap<>(current.getRelevanceWeightsSummary());
        if (request.getRelevanceWeightUpdates() != null) {
            updatedWeights.putAll(request.getRelevanceWeightUpdates());
        }

        String reason = request.getChangeReason() != null ? request.getChangeReason() : "Configuration update by " + actorEmail;

        SearchCentralizedConfigSnapshot newSnapshot = SearchCentralizedConfigSnapshot.builder()
                .version(newVersion)
                .activatedAt(LocalDateTime.now())
                .activatedBy(actorEmail != null ? actorEmail : "admin")
                .activationReason(reason)
                .defaultPageSize(request.getDefaultPageSize() != null ? request.getDefaultPageSize() : current.getDefaultPageSize())
                .maxPageSize(request.getMaxPageSize() != null ? request.getMaxPageSize() : current.getMaxPageSize())
                .maxQueryLength(request.getMaxQueryLength() != null ? request.getMaxQueryLength() : current.getMaxQueryLength())
                .maxResultWindow(current.getMaxResultWindow())
                .maxConcurrentSearches(request.getMaxConcurrentSearches() != null ? request.getMaxConcurrentSearches() : current.getMaxConcurrentSearches())
                .searchTimeoutMs(request.getSearchTimeoutMs() != null ? request.getSearchTimeoutMs() : current.getSearchTimeoutMs())
                .maxRetryAttempts(request.getMaxRetryAttempts() != null ? request.getMaxRetryAttempts() : current.getMaxRetryAttempts())
                .activeFeatureFlags(updatedFlags)
                .relevanceWeightsSummary(updatedWeights)
                .build();

        currentSnapshotRef.set(newSnapshot);

        versionHistory.add(SearchConfigVersionRecord.builder()
                .version(newVersion)
                .timestamp(LocalDateTime.now())
                .actorEmail(actorEmail)
                .changeReason(reason)
                .changeSummary("Updated configuration to version " + newVersion)
                .snapshot(newSnapshot)
                .build());

        // Cache eviction ensures stale cached queries do not retain prior configuration behavior
        invalidateSearchCaches(actorEmail);

        log.info("Activated HUSP search configuration version={} by actor={}", newVersion, actorEmail);
        return newSnapshot;
    }

    /**
     * Rolls back configuration to a specified prior valid version.
     */
    public SearchCentralizedConfigSnapshot rollbackConfiguration(long targetVersion, String actorEmail) {
        SearchConfigVersionRecord targetRecord = versionHistory.stream()
                .filter(r -> r.getVersion() == targetVersion)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown configuration version: " + targetVersion));

        long rollbackVersion = versionSequence.incrementAndGet();
        SearchCentralizedConfigSnapshot targetSnapshot = targetRecord.getSnapshot();

        SearchCentralizedConfigSnapshot restoredSnapshot = SearchCentralizedConfigSnapshot.builder()
                .version(rollbackVersion)
                .activatedAt(LocalDateTime.now())
                .activatedBy(actorEmail)
                .activationReason("Rollback to version " + targetVersion + " executed by " + actorEmail)
                .defaultPageSize(targetSnapshot.getDefaultPageSize())
                .maxPageSize(targetSnapshot.getMaxPageSize())
                .maxQueryLength(targetSnapshot.getMaxQueryLength())
                .maxResultWindow(targetSnapshot.getMaxResultWindow())
                .maxConcurrentSearches(targetSnapshot.getMaxConcurrentSearches())
                .searchTimeoutMs(targetSnapshot.getSearchTimeoutMs())
                .maxRetryAttempts(targetSnapshot.getMaxRetryAttempts())
                .activeFeatureFlags(new LinkedHashMap<>(targetSnapshot.getActiveFeatureFlags()))
                .relevanceWeightsSummary(new LinkedHashMap<>(targetSnapshot.getRelevanceWeightsSummary()))
                .build();

        currentSnapshotRef.set(restoredSnapshot);

        versionHistory.add(SearchConfigVersionRecord.builder()
                .version(rollbackVersion)
                .timestamp(LocalDateTime.now())
                .actorEmail(actorEmail)
                .changeReason("Rollback to version " + targetVersion)
                .changeSummary("Restored configuration snapshot from version " + targetVersion)
                .snapshot(restoredSnapshot)
                .build());

        invalidateSearchCaches(actorEmail);

        log.warn("Rolled back HUSP search configuration to prior version={} (new version={}) by actor={}",
                targetVersion, rollbackVersion, actorEmail);
        return restoredSnapshot;
    }

    public List<SearchConfigVersionRecord> getVersionHistory() {
        return Collections.unmodifiableList(versionHistory);
    }

    private void invalidateSearchCaches(String actor) {
        if (cacheServiceProvider != null) {
            SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
            if (cacheService != null) {
                try {
                    cacheService.clearAll();
                    log.info("Invalidated search caches following configuration change by {}", actor);
                } catch (Exception ex) {
                    log.warn("Cache eviction following configuration update logged warning: {}", ex.getMessage());
                }
            }
        }
    }
}

