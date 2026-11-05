package com.hyrrapp.search.observability;

import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Composite search capability health indicator for HUSP platform operations (Module 45).
 * <p>
 * Evaluates the end-to-end readiness of search capabilities across retrieval engines,
 * multi-tier caching, projection stores, and event ingestion.
 */
@Slf4j
@Component("searchPlatformHealthIndicator")
@RequiredArgsConstructor
public class SearchPlatformHealthIndicator implements HealthIndicator {

    private final OpenSearchHealthIndicator openSearchHealth;
    private final SearchCacheHealthIndicator cacheHealth;
    private final SearchIngestionHealthIndicator ingestionHealth;
    private final JobSearchProjectionRepository jobRepository;

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();

        try {
            Health osHealth = openSearchHealth.health();
            Health cHealth = cacheHealth.health();
            Health ingHealth = ingestionHealth.health();
            long activeJobs = jobRepository.count();

            details.put("searchCapability", "ACTIVE");
            details.put("opensearchIntegration", osHealth.getDetails().get("status"));
            details.put("cacheTier", cHealth.getDetails().get("status"));
            details.put("ingestionPipeline", ingHealth.getDetails().get("status"));
            details.put("activeJobProjections", activeJobs);

            return Health.up().withDetails(details).build();
        } catch (Exception ex) {
            log.warn("Search capability health evaluation failed: {}", ex.getMessage());
            details.put("searchCapability", "DEGRADED");
            details.put("error", ex.getMessage());
            return Health.down().withDetails(details).build();
        }
    }
}

