# MODULE 08: INDEX CONFIGURATION AND PROVISIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Index Configuration Properties

The job search index adheres to the externalized OpenSearch configuration parameters managed via `application.yaml` / environment variables:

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
```

---

## 2. Idempotent Provisioning Protocol

Provisioning is executed via `JobIndexProvisioner`:

```java
public ProvisioningResult provisionIndex();
```

### Protocol Steps
1. **Zero-Dependency Check**: If `hyrrapp.search.opensearch.enabled = false`, provisioning logs an informational trace and returns `SKIPPED_DISABLED`. The service operates transparently using `LocalProjectionSearchEngine`.
2. **Existence Check**: If OpenSearch is reachable, the provisioner queries `client.indices().exists("hirrapp_jobs_v1")`.
   - If the index exists, it logs `OpenSearch job index [hirrapp_jobs_v1] already exists. Non-destructive check passed.` and returns `ALREADY_EXISTS`. **It never drops, deletes, or recreates existing indices.**
3. **Index Creation & Alias Setup**: If the index does not exist:
   - Deserializes `IndexSettings` and `TypeMapping` from `opensearch/mappings/jobs-index-v1.json`.
   - Executes `client.indices().create(...)` with the settings, mappings, and aliases (`hirrapp_jobs_read`, `hirrapp_jobs_write`).
   - Returns `CREATED`.
4. **Resilience**: Any cluster network timeout or connection error is caught, logged with correlation context, and returned as `ERROR` without throwing unhandled runtime exceptions.

