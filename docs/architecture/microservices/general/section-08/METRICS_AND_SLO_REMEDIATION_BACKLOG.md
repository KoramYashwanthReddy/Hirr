# MODULE 24 — REMEDIATION BACKLOG
## Continuous Observability Hardening, Alert Tuning, and Post-Migration Items

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### Backlog Items

| Item ID | Component | Description | Priority | Target Phase / Module |
| :--- | :--- | :--- | :---: | :---: |
| **REM-24-01** | Prometheus Micrometer Bridge | Add `micrometer-registry-prometheus` explicit starter dependency when production Prometheus scraping is activated. | P2 | Module 39 (Deployment) |
| **REM-24-02** | SLO Baseline Certification | Measure 30 days of continuous production traffic to transition candidate SLOs from provisional to certified. | P2 | Module 40 (Go-Live Readiness) |
| **REM-24-03** | Dynamic Alert Tuning | Fine-tune alert evaluation windows and jitter based on staging load test patterns. | P3 | Module 25 (Resilience) |
| **REM-24-04** | Distributed Cache Eviction Gauges | Expose Redis keyspace notification events for cache eviction velocity when clustering is enabled. | P3 | Module 38 (Performance Tuning) |
