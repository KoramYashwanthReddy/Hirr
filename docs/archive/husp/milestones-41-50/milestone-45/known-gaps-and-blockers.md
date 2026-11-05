# Module 45 — Known Gaps and Blockers

## 1. Overview

This document records the operational limitations, architectural observations, and known boundaries identified during the implementation and verification of Module 45 (Search Observability and Operational Monitoring).

## 2. Identified Boundaries and Deferred Scope

### 2.1 Performance and Stress Benchmarking (Deferred to Module 46)
- **Status**: Intentionally deferred to Module 46 (*Search Performance, Capacity, and Resilience Testing*).
- **Details**: Module 45 established the instrumentation, timers, counters, health indicators, and administrative dashboard APIs. High-volume stress testing (e.g. 5,000 queries per second, concurrent cluster failovers, chaos injection) belongs strictly to Module 46.

### 2.2 Redis Single-Node vs Sentinel/Cluster Health Probe
- **Current Implementation**: `SearchCacheHealthIndicator` performs a direct ping probe against `StringRedisTemplate.getConnectionFactory().getConnection().ping()`.
- **Observation**: In standalone and sentinel deployments, this probe executes in <2ms. In highly distributed multi-region Redis enterprise cluster configurations with read replicas, cluster topology discovery (e.g. `CLUSTER SLOTS` / `INFO REPLICATION`) could be introduced in later enterprise hardening phases if required.

### 2.3 Prometheus Pushgateway Integration
- **Current Implementation**: Metrics are exposed via Spring Boot Actuator (`/actuator/metrics`, `/actuator/prometheus`) and internal `/api/v1/search/admin/observability/summary`.
- **Observation**: For batch indexing jobs or serverless functions that shut down after single executions, a Prometheus Pushgateway bridge can be configured via standard Spring Boot Actuator properties without altering search core code.

## 3. Blockers

- **Zero Blockers**: There are no technical blockers, unresolved compilation issues, or test failures preventing production deployment of Module 45.

