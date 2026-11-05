# MODULE 20 REMEDIATION BACKLOG

## Kafka Platform & Topic Governance

**Current Status:** All Phase D Module 20 requirements satisfied. Zero blocking defects.

---

## Backlog Items & Future Phase Dependencies

| ID | Item Description | Severity | Target Module | Mitigation / Status |
| :--- | :--- | :---: | :---: | :--- |
| **REM-20-01** | Implement Consumer Inbox deduplication table and service | High | Module 21 | Topics and partition keys configured to support consumer-side deduplication. |
| **REM-20-02** | Consumer group lag monitoring via Micrometer / Prometheus | Medium | Module 23 | Metrics exposed via Spring Boot Actuator health indicator. |
| **REM-20-03** | Schema Registry deployment in production Kubernetes cluster | Low | Module 42 | CloudEvents envelope and JSON schema versioning enforced in Module 20. |\n