# Module 16 Remediation Backlog

## Remaining Persistence Work Mapped to Modules 17, 18, and Subsequent Phases

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 16 of 50 — Scalar IDs & Domain Reference Refactor  
**Status:** Baseline Final  

---

| Backlog ID | Severity | Description | Target Module | Verification Plan |
|---|---|---|---|---|
| **REM-16-01** | **CRITICAL** | Physical DDL foreign-key severance: Drop 62 cross-domain constraints in migration scripts; add scalar B-tree indexes | **Module 17** | `DatabaseMigrationGovernanceTest` |
| **REM-16-02** | **CRITICAL** | Per-service database schema generation: Create Flyway versioned schemas per target microservice | **Module 17** | `SchemaIsolationStrategyTest` |
| **REM-16-03** | **HIGH** | Transactional Outbox schema and repository implementation | **Module 18** | Outbox test suite |
| **REM-16-04** | **HIGH** | Outbox relay background worker and poison-event handling | **Module 19** | Relay resilience tests |
| **REM-16-05** | **HIGH** | Kafka event publisher and consumer idempotency inbox | **Module 20 / 21** | Kafka contract tests |
| **REM-16-06** | **MEDIUM** | Consolidate duplicate `Company` and `JobPosting` entity definitions between `superadmin` and domain packages | **Module 17 / 22** | Clean compile verification |
| **REM-16-07** | **MEDIUM** | Dynamic Job Form Feign client extraction for remote validation across services | **Module 23** | Dynamic form integration tests |
