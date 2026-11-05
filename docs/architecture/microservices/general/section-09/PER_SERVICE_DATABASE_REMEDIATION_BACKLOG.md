# Module 17 Remediation Backlog

## Tracked Architecture Remediation Items & Migration Roadmap for Modules 18–22

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  

---

| Item ID | Severity | Domain | Finding / Risk | Required Remediation | Milestone Dependency |
|---|---|---|---|---|---|
| **REM-17-01** | High | Outbox | Dual-write vulnerability between relational entity writes and event publishing | Implement Transactional Outbox pattern with `outbox_events` table and publisher | Module 18 & 19 |
| **REM-17-02** | High | Kafka | Kafka cluster topic partitioning and dead-letter queue governance needed | Deploy Kafka platform governance, topics, and schema registry | Module 20 |
| **REM-17-03** | Medium | Deduplication | Consumer inbox deduplication needed to guarantee at-least-once idempotency | Implement Consumer Inbox table and idempotency filter | Module 21 |
| **REM-17-04** | Medium | Contracts | Domain event contracts require CloudEvents standard validation | Generate JSON schema contract tests for all domain events | Module 22 |
| **REM-17-05** | Low | Deployment | Local multi-service docker-compose needs automated database creation script | Add entrypoint init script for `postgres-services` container | Module 18 |
