# MODULE 03: HEALTH AND READINESS SPECIFICATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Architectural Philosophy for Health Probes

In enterprise microservices architectures, **liveness** and **readiness** probes must adhere to strict behavioral contracts:

1. **Liveness Probe Contract (`/actuator/health/liveness`)**:
   - Assesses **only** whether the JVM process is alive, unblocked, and actively progressing.
   - **Must NEVER fail due to downstream dependency outages** (e.g., OpenSearch cluster offline, PostgreSQL network partition, Kafka broker rebalance).
   - Failing a liveness probe causes container orchestrators (Kubernetes / Docker) to forcibly kill and restart the container, turning transient network blips into catastrophic cascading crash loops.

2. **Readiness Probe Contract (`/actuator/health/readiness`)**:
   - Assesses whether the service is currently capable of handling incoming search queries.
   - When OpenSearch is enabled, queries the cluster health ping.
   - When OpenSearch is disabled, validates the availability of the local projection engine.

---

## 2. OpenSearch Health Contributor Implementation

The component `com.hyrrapp.search.observability.OpenSearchHealthIndicator` participates in Spring Boot's Health Contributor SPI:

```java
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
            details.put("status", "UNREACHABLE");
            details.put("hosts", properties.getHosts());
            details.put("error", e.getMessage());
            return Health.down().withDetails(details).build();
        }
    }
}
```

---

## 3. Sample Health Endpoint Responses

### A. Local Development Mode (`opensearch.enabled=false`)
```json
{
  "status": "UP",
  "components": {
    "opensearchHealthIndicator": {
      "status": "UP",
      "details": {
        "status": "LOCAL_FALLBACK",
        "engine": "LocalProjectionSearchEngine",
        "opensearchIntegration": "disabled",
        "message": "OpenSearch cluster integration is disabled; operating via local projection engine"
      }
    },
    "livenessProbe": {
      "status": "UP"
    }
  }
}
```

### B. Cluster Mode Connected (`opensearch.enabled=true`, Cluster Online)
```json
{
  "status": "UP",
  "components": {
    "opensearchHealthIndicator": {
      "status": "UP",
      "details": {
        "status": "CONNECTED",
        "hosts": "http://opensearch-services:9200",
        "clusterState": "HEALTHY"
      }
    }
  }
}
```

### C. Cluster Mode Degraded (`opensearch.enabled=true`, Cluster Unreachable)
```json
{
  "status": "DOWN",
  "components": {
    "opensearchHealthIndicator": {
      "status": "DOWN",
      "details": {
        "status": "UNREACHABLE",
        "hosts": "http://opensearch-services:9200",
        "error": "Connection refused: connect"
      }
    }
  }
}
```

