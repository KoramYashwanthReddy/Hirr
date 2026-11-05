package com.hyrrapp.search.observability;

import com.hyrrapp.search.ingestion.SearchIngestionConsumerProperties;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Health indicator for HUSP search ingestion and event inbox processing (Module 45).
 */
@Slf4j
@Component("searchIngestionHealthIndicator")
@RequiredArgsConstructor
public class SearchIngestionHealthIndicator implements HealthIndicator {

    private final SearchIngestionConsumerProperties consumerProperties;
    private final SearchInboxEventRepository inboxEventRepository;
    private final SearchTombstoneRepository tombstoneRepository;

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();

        try {
            long inboxCount = inboxEventRepository.count();
            long tombstoneCount = tombstoneRepository.count();

            details.put("status", "ACTIVE");
            details.put("dltRoutingEnabled", consumerProperties.isEnableDltRouting());
            details.put("processedInboxEvents", inboxCount);
            details.put("activeTombstones", tombstoneCount);
            details.put("antiResurrectionProtection", "ENGAGED");

            return Health.up().withDetails(details).build();
        } catch (Exception ex) {
            log.warn("Search ingestion health indicator query failed: {}", ex.getMessage());
            details.put("status", "DEGRADED");
            details.put("error", ex.getMessage());
            return Health.down().withDetails(details).build();
        }
    }
}

