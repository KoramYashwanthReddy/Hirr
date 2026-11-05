package com.hyrrapp.search.observability;

import com.hyrrapp.search.config.OpenSearchProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component("opensearchHealthIndicator")
@RequiredArgsConstructor
public class OpenSearchHealthIndicator implements HealthIndicator {

    private final OpenSearchProperties properties;
    private final ObjectProvider<OpenSearchClient> clientProvider;

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();

        if (!properties.isEnabled()) {
            details.put("status", "LOCAL_FALLBACK");
            details.put("engine", "LocalProjectionSearchEngine");
            details.put("opensearchIntegration", "disabled");
            details.put("message", "OpenSearch cluster integration is disabled; operating via local projection engine");
            return Health.up().withDetails(details).build();
        }

        OpenSearchClient client = clientProvider.getIfAvailable();
        if (client == null) {
            details.put("status", "UNCONFIGURED");
            details.put("hosts", properties.getHosts());
            details.put("error", "OpenSearch is enabled in configuration but OpenSearchClient bean is unavailable");
            return Health.down().withDetails(details).build();
        }

        try {
            boolean isAlive = client.ping().value();
            if (isAlive) {
                details.put("status", "CONNECTED");
                details.put("hosts", properties.getHosts());
                details.put("clusterState", "HEALTHY");
                return Health.up().withDetails(details).build();
            } else {
                details.put("status", "UNRESPONSIVE");
                details.put("hosts", properties.getHosts());
                details.put("error", "OpenSearch ping returned false");
                return Health.down().withDetails(details).build();
            }
        } catch (Exception e) {
            log.warn("OpenSearch cluster health check failed against {}: {}", properties.getHosts(), e.getMessage());
            details.put("status", "UNREACHABLE");
            details.put("hosts", properties.getHosts());
            details.put("error", e.getMessage());
            return Health.down().withDetails(details).build();
        }
    }
}
