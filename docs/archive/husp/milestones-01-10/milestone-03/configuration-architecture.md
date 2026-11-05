# MODULE 03: CONFIGURATION ARCHITECTURE

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Architectural Principles

The HUSP configuration architecture follows the **12-Factor App methodology** and Spring Boot hierarchical configuration model:
1. **Strict Separation of Config and Code**: No hardcoded credentials, connection URLs, hostnames, or cluster topologies exist in compiled classes.
2. **Predictable Precedence Hierarchy**:
   - Command-line arguments (`--hyrrapp.search.opensearch.enabled=true`)
   - OS Environment variables (`OPENSEARCH_HOSTS=http://opensearch-cluster:9200`)
   - Profile-specific application config (`application-test.yaml`, `application-prod.yaml`)
   - Default application configuration (`application.yaml`)
3. **Fail-Safe Defaults**: Default configuration values are calibrated for zero-dependency local developer workstation execution (`hyrrapp.search.opensearch.enabled: false`).

---

## 2. Configuration Hierarchy Diagram

```mermaid
flowchart TD
    ENV[OS Environment Variables / Secret Manager] --> APP_YAML[application.yaml]
    APP_TEST[application-test.yaml] --> SPRING_CTX[Spring Application Context]
    APP_YAML --> SPRING_CTX
    
    SPRING_CTX --> OS_PROPS[OpenSearchProperties Bean]
    SPRING_CTX --> SEC_PROPS[SearchSecurityConfiguration]
    
    OS_PROPS --> OS_CLIENT{opensearch.enabled == true?}
    OS_CLIENT -- Yes --> CLIENT_BEAN[OpenSearchClient Bean (ApacheHttpClient5Transport)]
    OS_CLIENT -- No --> NO_OP[Zero External Cluster Calls]
    
    SPRING_CTX --> HEALTH[OpenSearchHealthIndicator]
    HEALTH --> ACTUATOR[/actuator/health]
```

---

## 3. Configuration Component Mapping

### A. OpenSearchProperties (`com.hyrrapp.search.config.OpenSearchProperties`)
- **Prefix**: `hyrrapp.search.opensearch`
- **Managed Properties**:
  - `enabled` (boolean, default: `false`)
  - `hosts` (String, default: `http://localhost:9200`)
  - `connectionTimeoutMs` (int, default: `3000`)
  - `socketTimeoutMs` (int, default: `5000`)
  - `maxConnections` (int, default: `50`)
  - `maxConnectionsPerRoute` (int, default: `25`)
  - `username` (String, nullable)
  - `password` (String, nullable)
  - `tlsEnabled` (boolean, default: `false`)

### B. Fallback Search Engine (`com.hyrrapp.search.engine.LocalProjectionSearchEngine`)
- Provides immediate search response over in-memory or PostgreSQL search projection tables (`job_search_projection`, `candidate_search_projection`, `company_search_projection`).
- Enables continuous integration and local feature testing without requiring a live OpenSearch cluster.

### C. Search Observability (`com.hyrrapp.search.observability.OpenSearchHealthIndicator`)
- Plugs directly into Spring Boot Health Contributor SPI.
- Reports status `LOCAL_FALLBACK` when disabled.
- Pings cluster and reports `CONNECTED` or `UNREACHABLE` with diagnostic host metadata when enabled.

---

## 4. Operational Profiles

| Profile Name | Purpose | Database Engine | OpenSearch Status | Cache Provider |
| :--- | :--- | :--- | :--- | :--- |
| **test** | Automated Maven Unit & Integration Tests | H2 in PostgreSQL Mode | Disabled (`enabled: false`) | In-Memory Mock |
| **dev** | Local Developer Host Execution | PostgreSQL (`127.0.0.1:5433`) | Local Fallback or Docker | Redis (`127.0.0.1:6380`) |
| **prod** | Containerized Kubernetes / Docker Compose | PostgreSQL (`postgres-services:5432`) | Cluster Enabled (`opensearch-services:9200`) | Redis Cluster (`redis-services:6379`) |

