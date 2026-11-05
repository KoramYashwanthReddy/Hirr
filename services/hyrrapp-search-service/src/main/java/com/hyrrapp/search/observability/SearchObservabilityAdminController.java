package com.hyrrapp.search.observability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Privileged administrator controller for HUSP search observability and operational monitoring (Module 45).
 * <p>
 * Accessible only to authenticated platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 * Exposes non-sensitive operational summaries and metric catalog definitions without any personal or confidential data.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/observability")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchObservabilityAdminController {

    private final SearchOperationMetrics metrics;
    private final SearchPlatformHealthIndicator platformHealth;
    private final SearchTombstoneRepository tombstoneRepository;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<SearchObservabilitySummaryDto>> getSummary() {
        Map<String, Long> localSnapshot = metrics.getLocalCountersSnapshot();

        Map<String, Long> byDomain = new LinkedHashMap<>();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        long totalRequests = 0L;

        for (Map.Entry<String, Long> entry : localSnapshot.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("requests.")) {
                String[] parts = key.split("\\.");
                if (parts.length >= 3) {
                    String domain = parts[1];
                    String status = parts[2];
                    long val = entry.getValue();
                    byDomain.put(domain, byDomain.getOrDefault(domain, 0L) + val);
                    byStatus.put(status, byStatus.getOrDefault(status, 0L) + val);
                    totalRequests += val;
                }
            }
        }

        Map<String, Object> cacheMap = new LinkedHashMap<>();
        SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null) {
            cacheMap.put("hits", cacheService.getMetrics().getHits().get());
            cacheMap.put("misses", cacheService.getMetrics().getMisses().get());
            cacheMap.put("hitRate", cacheService.getMetrics().getHitRate());
            cacheMap.put("l1Size", cacheService.getL1Size());
            cacheMap.put("fallbacks", cacheService.getMetrics().getFallbacks());
            cacheMap.put("evictions", cacheService.getMetrics().getEvictions().get());
        }

        Map<String, Object> ingestionMap = new LinkedHashMap<>();
        ingestionMap.put("received", localSnapshot.getOrDefault("husp.search.ingestion.received", 0L));
        ingestionMap.put("indexed", localSnapshot.getOrDefault("husp.search.ingestion.indexed", 0L));
        ingestionMap.put("deleted", localSnapshot.getOrDefault("husp.search.ingestion.deleted", 0L));

        Map<String, String> healthMap = new LinkedHashMap<>();
        try {
            org.springframework.boot.health.contributor.Health health = platformHealth.health();
            healthMap.put("overall", health.getStatus().getCode());
            health.getDetails().forEach((k, v) -> healthMap.put(k, String.valueOf(v)));
        } catch (Exception ex) {
            healthMap.put("overall", "UNKNOWN");
        }

        SearchObservabilitySummaryDto summary = SearchObservabilitySummaryDto.builder()
                .timestamp(LocalDateTime.now())
                .status("HEALTHY")
                .totalRequests(totalRequests)
                .requestsByDomain(byDomain)
                .requestsByStatus(byStatus)
                .cacheMetrics(cacheMap)
                .ingestionMetrics(ingestionMap)
                .activeTombstonesCount(tombstoneRepository.count())
                .componentHealth(healthMap)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Search observability summary retrieved successfully", summary));
    }

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<SearchMetricDefinitionDto>>> getCatalog() {
        List<SearchMetricDefinitionDto> catalog = List.of(
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.requests")
                        .type("Counter")
                        .unit("requests")
                        .description("Total number of search requests received across endpoints")
                        .allowedTags(List.of("domain", "status", "auth_tier"))
                        .emissionPoint("GlobalSearchController / UnifiedSearchExecutionPort")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.duration")
                        .type("Timer")
                        .unit("nanoseconds")
                        .description("Execution duration of search requests from API boundary to response")
                        .allowedTags(List.of("domain", "status"))
                        .emissionPoint("GlobalSearchController / UnifiedSearchExecutionPort")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.results.count")
                        .type("DistributionSummary")
                        .unit("items")
                        .description("Distribution of returned search hit counts")
                        .allowedTags(List.of("domain"))
                        .emissionPoint("GlobalSearchController")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.retrieval.duration")
                        .type("Timer")
                        .unit("nanoseconds")
                        .description("Duration of retrieval operations against OpenSearch or local engine")
                        .allowedTags(List.of("engine", "domain", "status"))
                        .emissionPoint("OpenSearchMultiFieldRetrievalEngine / LocalProjectionSearchEngine")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.cache.operations")
                        .type("Counter")
                        .unit("operations")
                        .description("Cache hit, miss, put, and eviction operations across L1 and L2 tiers")
                        .allowedTags(List.of("tier", "op", "outcome"))
                        .emissionPoint("DualTierSearchCacheManager")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.cache.duration")
                        .type("Timer")
                        .unit("nanoseconds")
                        .description("Cache lookup and serialization latency")
                        .allowedTags(List.of("tier", "op"))
                        .emissionPoint("DualTierSearchCacheManager")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.deletion.operations")
                        .type("Counter")
                        .unit("operations")
                        .description("Count of authoritative deletion, GDPR purge, and tenant purge operations")
                        .allowedTags(List.of("op", "status"))
                        .emissionPoint("DefaultSearchDataDeletionService")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.ingestion.received")
                        .type("Counter")
                        .unit("events")
                        .description("Kafka search ingestion events received")
                        .allowedTags(List.of("domain"))
                        .emissionPoint("SearchIngestionWorker")
                        .build(),
                SearchMetricDefinitionDto.builder()
                        .metricName("husp.search.errors")
                        .type("Counter")
                        .unit("errors")
                        .description("Categorized search failure events")
                        .allowedTags(List.of("category", "domain"))
                        .emissionPoint("SearchExceptionHandler / GlobalSearchController")
                        .build()
        );

        return ResponseEntity.ok(ApiResponse.success("Search metric catalog retrieved successfully", catalog));
    }

    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<Void>> resetLocalMetrics() {
        metrics.reset();
        return ResponseEntity.ok(ApiResponse.success("Local search metrics reset successfully", null));
    }
}

