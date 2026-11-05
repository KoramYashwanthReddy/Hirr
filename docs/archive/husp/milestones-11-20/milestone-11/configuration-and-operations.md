# MODULE 11: CONFIGURATION AND OPERATIONS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This standard defines the externalized configuration properties, timeout bounds, and operational controls governing multi-tenant search index lifecycle management across dev, staging, and production environments.

---

## 2. Configuration Properties Reference

All search index settings are externalized under `search.opensearch.*` in `application.yml` and managed via `OpenSearchProperties`:

```yaml
search:
  opensearch:
    enabled: true
    uris:
      - "http://localhost:9200"
    connection-timeout-ms: 5000
    read-timeout-ms: 10000
    ssl:
      enabled: false
      verify-hostname: true
    auth:
      type: "none" # Options: none, basic, aws-sigv4
      username: ""
      password: ""
    indices:
      auto-provision: true
      strict-dynamic-mapping: true
      default-shards: 1
      default-replicas: 0
```

---

## 3. Environment Topologies

| Environment | Primary Shards | Replicas | Refresh Interval | Cluster Health Target |
| :--- | :--- | :--- | :--- | :--- |
| **Local Dev / Test** | 1 | 0 | 1s | Yellow / Single-node |
| **Staging** | 1 | 1 | 1s | Green / Multi-node |
| **Production** | 2 | 2 | 1s | Green / Multi-node across AZs |

---

## 4. Operational Safety Controls

1. **Zero Hardcoded Secrets**: All OpenSearch credentials (`username`, `password`, `ssl.truststore`) are externalized via environment variables (`OPENSEARCH_USERNAME`, `OPENSEARCH_PASSWORD`).
2. **Cluster Health Verification**: Handled by `OpenSearchHealthIndicator`, checking cluster connectivity and response latency before routing traffic.
3. **Emergency Read-Only Lock**: If cluster disk watermark exceeds 85%, operators can transition index states to `READ_ONLY` via `SearchIndexLifecycleManager.transitionState(family, READ_ONLY, "Disk threshold reached")`.

