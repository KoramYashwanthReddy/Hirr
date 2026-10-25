# MODULE 29 — REMEDIATION BACKLOG

**Project:** HirrApp
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Open for Post-Extraction Optimization

---

## 1. Prioritized Remediation Items

| ID | Finding | Severity | Proposed Fix | Dependency | Target Module |
|:---|:---|:---|:---|:---|:---|
| **REM-29-01** | Production Kafka Event Topic Binding for Identity | Medium | Implement asynchronous Kafka event publisher for `UserRegisteredEvent` in addition to synchronous HTTP provisioning client | Kafka Broker Cluster | Phase G / Module 35 |
| **REM-29-02** | Distributed Tracing Propagation across S2S Init | Low | Ensure OpenTelemetry W3C traceparent headers propagate automatically in `ProfileProvisioningClient` | Micrometer Tracing | Module 35 |
| **REM-29-03** | Automated Asynchronous Background Reconciliation Worker | Low | Implement scheduled Spring task to run orphan detection queries and emit metrics | Redis / Scheduler | Module 36 |
| **REM-29-04** | Profile Picture Binary Storage Extraction | Low | Fully isolate profile avatar upload endpoints to S3/MinIO microservice storage adapter | Storage Domain | Phase G |
