# Module 30 — Gaps, Limitations, and Future Roadmap Handoff

## 1. Current Module Scope Boundaries
Module 30 strictly delivers **Search Ranking Configuration and Feature Management**.
To preserve architectural boundaries and prevent scope creep, the following capabilities are explicitly deferred to subsequent modules:

1. **Relevance Benchmarking and Regression Testing (Assigned to Module 31)**:
   - Automated offline ground-truth evaluation datasets.
   - Precision@K, Recall@K, and NDCG benchmarking pipelines.
   - Quality gates preventing relevance regressions during parameter updates.
2. **Search Analytics, Telemetry, and Query Performance Metrics (Assigned to Modules 32–33)**:
   - Long-term Click-Through Rate (CTR) telemetry and search attribution tracking.
   - Real-time Prometheus metrics exporter for query latency percentiles.
3. **External Distributed Feature Store or Remote Flag Service**:
   - The current implementation intentionally uses an in-memory, thread-safe `AtomicReference` snapshot backed by Spring Boot properties.
   - It does not introduce external third-party dependencies (e.g. LaunchDarkly, Unleash, Consul, ZooKeeper).
   - In a multi-replica deployment, cluster-wide propagation will be addressed via the canonical messaging/distributed cache modules (e.g. Kafka broadcast or Redis pub/sub).

## 2. Identified Limitations and Mitigations

| Limitation | Impact | Mitigation / Future Handoff |
|---|---|---|
| In-Memory Runtime Overrides | Runtime mutations made via `PUT /config` apply to the local service instance and revert on pod restart. | Intended design for rapid operational tuning. Long-term persistent changes should be codified into profile YAML or Kubernetes ConfigMaps. |
| In-Memory Audit Trail Buffer | Audit logs are retained in a circular buffer of 200 entries and reset on service restart. | Audit events are also emitted to the SLF4J structured log stream (`HUSP Ranking Config Audit`), which centralized logging agents (FluentBit/Datadog) collect permanently. |
| Strict Invariant Constraints | Administrators cannot disable explicit sort preservation under any circumstance. | Intentional design to protect user search intent and prevent accidental relevance override of explicit chronological or compensation sorts. |

## 3. Handoff to Module 31
Module 30 provides the necessary programmatic and administrative switches for tuning weights, clamping limits, and toggling ranking strategies.
Module 31 will utilize these configuration controls to run automated relevance benchmarking, compute evaluation metrics, and assert ranking quality against gold-standard query suites.

