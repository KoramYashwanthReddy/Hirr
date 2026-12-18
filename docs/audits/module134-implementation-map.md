# Module 134 audit implementation map

This map records code evidence for the existing enterprise audit subsystem as inspected during Module 61 work on 2026-12-05. It is not a claim of full functional or production verification.

| Invariant | Source evidence | Current limit |
|---|---|---|
| INV-AUD-01: versioned audit events and immutability | `AuditPlatformEventEntity`, `EnterpriseAuditIntegrityServiceImpl.recordEvent`, Flyway `V1_4__iam_audit_ledger.sql`, and `V1_46__protect_audit_platform_events_append_only.sql` | The new PostgreSQL trigger has not been tested against a running database in this checkout. |
| INV-AUD-02: SHA-256 hash chaining | `EnterpriseAuditIntegrityServiceImpl.computeCanonicalHash` and `verifyIntegrity` | Full-chain verification checks genesis and the partition tail; independent signed anchoring is not established. |
| INV-AUD-03: sequence allocation | `AuditChainPartitionRepository.findByPartitionKeyWithLock`, partition sequence update, and unique `(chain_partition_key, chain_sequence)` constraint | Concurrent first creation of a partition still requires PostgreSQL concurrency verification. |
| INV-AUD-04: Auditor Zero-Mutation Guard | `EnterpriseAuditIntegrityServiceImpl.assertNotAuditor` and `[api-route-redacted]` authorization in `SecurityConfig` | All audit and compliance role combinations require HTTP security tests. |
| INV-AUD-05: evidence checksums | `AuditEvidenceRepository` and `EnterpriseAuditIntegrityServiceImpl.verifyEvidenceContent` | External evidence storage behavior is not established here. |
| INV-AUD-06: Legal Hold Absolute Deletion Override | Active hold checks in `EnterpriseAuditIntegrityServiceImpl.executeRetention` | No actual purge or archive is performed by the current retention implementation. |
| INV-AUD-07: bounded retention execution | Batch limit and `AuditRetentionRunEntity` in `EnterpriseAuditIntegrityServiceImpl` | Live mode records counts but does not yet execute a purge or archive. |
| INV-AUD-08: reporting and CSV protection | `EnterpriseAuditIntegrityServiceImpl` report generation and CSV sanitization | Report completeness and export semantics require endpoint and browser testing. |

The Audit Admin React page reads `[api-route-redacted]`, `/summary`, and `/integrity/verify`. Its page export is explicitly unsigned and contains only loaded records. The Module 61 review in `module-61-iam-audit-integration-2026-12-05.md` tracks remaining integration work.
