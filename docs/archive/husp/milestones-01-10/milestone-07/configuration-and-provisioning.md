# MODULE 07: CONFIGURATION AND PROVISIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Configuration Properties

The candidate index and OpenSearch integration are driven by externalized Spring Boot properties in `application.yaml` / environment variables:

```yaml
hyrrapp:
  search:
    opensearch:
      enabled: ${OPENSEARCH_ENABLED:false}
      hosts: ${OPENSEARCH_HOSTS:http://localhost:9200}
      connection-timeout-ms: ${OPENSEARCH_CONNECT_TIMEOUT_MS:3000}
      socket-timeout-ms: ${OPENSEARCH_SOCKET_TIMEOUT_MS:5000}
      max-connections: ${OPENSEARCH_MAX_CONNECTIONS:50}
      max-connections-per-route: ${OPENSEARCH_MAX_PER_ROUTE:25}
      username: ${OPENSEARCH_USERNAME:}
      password: ${OPENSEARCH_PASSWORD:}
      tls-enabled: ${OPENSEARCH_TLS_ENABLED:false}
```

---

## 2. Idempotent Provisioning Protocol

Provisioning is orchestrated by `CandidateIndexProvisioner`:

```java
public ProvisioningResult provisionIndex();
```

### Execution Behavior
1. **Zero-Dependency Check**: If `hyrrapp.search.opensearch.enabled = false`, provisioning logs an informational message and returns `SKIPPED_DISABLED`. The service runs seamlessly using local projections without requiring OpenSearch.
2. **Existence Check**: If OpenSearch is reachable, the provisioner queries `client.indices().exists("hirrapp_candidates_v1")`.
   - If the index exists, it logs `OpenSearch candidate index [hirrapp_candidates_v1] already exists. Non-destructive check passed.` and returns `ALREADY_EXISTS`. **It never drops, deletes, or recreates existing indices.**
3. **Index Creation**: If the index does not exist:
   - Deserializes `IndexSettings` and `TypeMapping` from `opensearch/mappings/candidates-index-v1.json`.
   - Executes `client.indices().create(...)` with the settings, mappings, and aliases (`hirrapp_candidates_read`, `hirrapp_candidates_write`).
   - Returns `CREATED`.
4. **Error Resilience**: Network or cluster exceptions are caught, logged with correlation context, and returned as `ERROR` without crashing the application.

