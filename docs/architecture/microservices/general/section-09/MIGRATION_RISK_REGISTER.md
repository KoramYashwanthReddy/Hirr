# Microservices Migration Risk Register
## Comprehensive 20-Pillar Enterprise Risk Catalog, Preventive Safeguards, and Recovery Protocols

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-RISK-REGISTER-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Canonical Reference  

---

## 1. Risk Evaluation Methodology

Risks are evaluated using standard enterprise failure mode criteria:
- **Likelihood:** Low (L), Medium (M), High (H)
- **Impact:** Low (L), Medium (M), High (H), Critical (C)
- **Severity Classification:**
  - **CRITICAL:** Credible risk of data corruption, financial inconsistency, unauthorized PII access, or extended system downtime.
  - **HIGH:** Blocks service extraction, introduces distributed deadlocks, or creates severe operational friction.
  - **MEDIUM:** Maintainability, testing, or latency degradation with a feasible remediation path.
  - **LOW:** Minor configuration, logging, or documentation cleanup.

---

## 2. Comprehensive 20-Pillar Migration Risk Register

| Risk ID | Risk Category | Sev | Description & Observed Evidence | Likelihood | Impact | Preventive Control | Detection Method | Mitigation & Rollback Action | Owner | Target Module | Status |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **RSK-01** | Incorrect Domain Ownership | **CRITICAL** | Monolith controllers query all domain tables directly (e.g. `SuperAdminController`). | H | C | Single-Writer rules in [DOMAIN_OWNERSHIP_MATRIX.md](DOMAIN_OWNERSHIP_MATRIX.md). | ArchUnit test banning cross-domain imports. | Route operations via domain APIs; enforce single writer. | Principal Architect | Module 02 | **MITIGATED** |
| **RSK-02** | Hidden JPA Coupling | **CRITICAL** | `CompanyMember` and `JobApplication` contain `@ManyToOne` entity joins to `User`. | H | C | Replace entity associations with scalar IDs (`userId`, `companyId`). | Schema linters & Hibernate mapping validation. | Sever entity graphs; refactor to scalar foreign keys (`REM-01`). | Lead Engineer | Module 15, 16 | **OPEN** |
| **RSK-03** | Duplicate Authoritative Writers | **CRITICAL** | Two services attempting to write to the same table during canary. | M | C | Strict single-writer invariant; ban dual-writing. | Database trigger raising exceptions on unapproved sessions. | Immediately freeze microservice writes; divert to monolith. | Database Architect | Module 04, 17 | **MITIGATED** |
| **RSK-04** | Data Loss / Duplication | **CRITICAL** | Unsynchronized backfills resulting in missing rows or duplicate keys. | M | C | Pre-cutover 6-dimensional reconciliation assertions. | Continuous reconciliation job checksums. | Freeze cutover; execute reverse backfill stream. | Database Architect | Module 04, 45 | **MITIGATED** |
| **RSK-05** | Incompatible Schema Changes | **HIGH** | Renaming database columns breaking running monolith versions. | M | H | Expand-and-Contract database evolution policy. | Flyway dry-run validation in CI against isolated DB. | Revert additive DDL; fix forward with non-breaking columns. | Database Architect | Module 17 | **MITIGATED** |
| **RSK-06** | Auth / RBAC Regressions | **CRITICAL** | Gateway forwards requests without validating token signatures. | M | C | Gateway JWT verification filter injecting `X-Auth-User-Id`. | Security integration test suite (WireMock + JWT). | Instant rollback of gateway routing flag; restore monolith auth. | Security Officer | Module 10 | **OPEN** |
| **RSK-07** | Gateway Routing Errors | **HIGH** | Incorrect AntPathMatcher pattern creating 404s or routing loops. | M | H | Versioned route testing and strict path prefix rules. | Gateway route smoke tests in staging. | Revert route definition to `target = "local"`. | Gateway Lead | Module 09, 13 | **OPEN** |
| **RSK-08** | Event Loss / Duplicate Writes | **CRITICAL** | Direct Kafka publishing inside Spring `@Transactional` failing on network glitch. | H | C | Transactional Outbox pattern + Consumer Inbox deduplication. | Outbox unsent event counter & consumer lag metrics. | Replay unacknowledged outbox events using relay worker. | Event Architect | Module 18, 19 | **OPEN** |
| **RSK-09** | Incompatible Event Schemas | **HIGH** | Field deletion causing deserialization crashes in consumer services. | M | H | Full schema compatibility policy; `@JsonIgnoreProperties`. | Kafka schema registry compatibility validation in CI. | Producer dual-publishes old and new event versions. | Integration Lead | Module 20, 22 | **MITIGATED** |
| **RSK-10** | Form Engine Incompatibility | **HIGH** | Modifying published form schema breaks historical candidate answers. | M | H | Published version immutability invariant; snapshot answers. | `TEST-FORM-005` historical answer rehydration suite. | Freeze published version; force creation of version $N+1$. | Form Engine Lead | Module 03, 31 | **MITIGATED** |
| **RSK-11** | Application Submit Failure | **CRITICAL** | Network latency on remote form validation causes apply timeouts. | M | C | 800ms Feign timeout + local Redis schema caching. | Application submission success rate metrics ($< 99\%$). | Serve schema from Redis cache; allow draft submission. | Application Lead | Module 32, 33 | **OPEN** |
| **RSK-12** | Subscription Quota Race | **HIGH** | Concurrent job postings exceed company allowed quota limits. | M | H | Optimistic locking on `QuotaUsageLedger` + reservation API. | Quota audit verification worker. | Release stale reservations via background reaper. | Billing Lead | Module 38 | **OPEN** |
| **RSK-13** | Cache Invalidation Errors | **MEDIUM** | Stale company or job data served after updates due to lost invalidation. | M | M | Event-driven cache eviction via Kafka `JobPublishedEvent`. | Cache hit/miss ratio & staleness probes. | Flush Redis domain key prefix (`redis-cli del job:*`). | SRE Lead | Module 24 | **OPEN** |
| **RSK-14** | Search Index Divergence | **MEDIUM** | Elasticsearch index out-of-sync with primary PostgreSQL database. | M | M | Idempotent event consumer rebuilding document on each event. | Nightly search index checksum comparison vs database. | Trigger full reindex job from primary database export. | Search Lead | Module 40 | **OPEN** |
| **RSK-15** | Insufficient Observability | **HIGH** | Cross-service failures impossible to debug without distributed traces. | H | H | Mandatory W3C `traceparent` propagation on all HTTP/Kafka. | Jaeger/OpenTelemetry span completion rate ($> 95\%$). | Fall back to correlated log aggregation via `X-Correlation-Id`. | SRE Lead | Module 23 | **OPEN** |
| **RSK-16** | Incomplete Rollback Procedure| **HIGH** | SRE on-call unable to revert traffic due to undocumented manual steps. | M | H | Automated single-command gateway route rollback in runbook. | Mandatory staging rollback drill before cutover approval. | Execute emergency kill-switch script. | SRE Lead | Module 04, 49 | **MITIGATED** |
| **RSK-17** | Missing Backups / Restore | **CRITICAL** | Data loss occurring with no verified point-in-time recovery backup. | L | C | Automated snapshot creation before every schema migration. | Automated restore verification in staging sandbox. | Point-in-time recovery (PITR) to pre-migration snapshot. | Database Architect | Module 45 | **MITIGATED** |
| **RSK-18** | Secret / Credential Leakage| **HIGH** | Database passwords or Stripe private keys committed to source Git. | L | H | Externalized environment secrets; GitGuardian CI pre-commit. | Automated CI credential scanning tools. | Rotate compromised credentials immediately; scrub Git history. | Security Officer | Module 07 | **MITIGATED** |
| **RSK-19** | Build / Deploy Dependency | **MEDIUM** | Shared library change forcing simultaneous deployment of 13 services. | M | M | Zero-persistence shared contracts library (`hyrrapp-shared-contracts`). | Enforce SemVer 2.0.0 and independent pom reactors. | Roll back shared contract release; publish additive minor ver. | Build Engineer | Module 05, 06 | **MITIGATED** |
| **RSK-20** | Operational Ownership Gaps | **HIGH** | Production incidents unassigned due to ambiguity over service owner. | M | H | Formal Service Tier & Ownership Matrix in [DOMAIN_OWNERSHIP_MATRIX.md](DOMAIN_OWNERSHIP_MATRIX.md). | PagerDuty rotation mapped to explicit domain services. | Escalate directly to Principal Architect & SRE Lead. | Engineering Director | Module 02, 04 | **MITIGATED** |
