# MODULE 11: CANONICAL INDEX REGISTRY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This standard formalizes the `CanonicalIndexRegistry`, which provides a thread-safe, centralized catalog of all managed HUSP domain search index families. The registry maintains live lifecycle state metadata, alias resolutions, shard topologies, and destructive-operation safeguards.

---

## 2. Managed Index Families

| Family Enum | Code | Physical Index | Read Alias | Write Alias | Schema Version | Tenancy Posture |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `CANDIDATE` | `candidate` | `hirrapp_candidates_v1` | `hirrapp_candidates_read` | `hirrapp_candidates_write` | 1 | Global with profile privacy gating. |
| `JOB` | `job` | `hirrapp_jobs_v1` | `hirrapp_jobs_read` | `hirrapp_jobs_write` | 1 | Tenant-scoped (`companyId`). |
| `COMPANY` | `company` | `hirrapp_companies_v1` | `hirrapp_companies_read` | `hirrapp_companies_write` | 1 | Self-referential tenant root (`companyId = sourceId`). |
| `DOCUMENT` | `document` | `hirrapp_documents_v1` | `hirrapp_documents_read` | `hirrapp_documents_write` | 1 | Tenant-scoped (`companyId`) with evidence access controls. |

---

## 3. Registry Metadata Structure

Each index family is tracked via `IndexFamilyMetadata`:
* `family`: `IndexFamily` enumeration constant.
* `lifecycleState`: `IndexLifecycleState` (`PLANNED`, `PROVISIONING`, `ACTIVE`, `DEGRADED`, etc.).
* `shards`: Number of primary shards (default: `1`).
* `replicas`: Number of replica shards (default: `0` for dev/test, scalable in prod).
* `schemaVersion`: Integer schema version (`1`).
* `strictDynamicMapping`: Enforces strict dynamic mapping (`true`).
* `readAlias`: Logical alias for search queries.
* `writeAlias`: Logical alias for ingestion and mutations.
* `isolationStrategy`: `TenantIsolationStrategy.SHARED_TENANT_AWARE`.
* `updatedAt`: Timestamp of last state change.
* `lastProvisioningMessage`: Informational or diagnostic status string.

---

## 4. Anti-Injection Target Resolution

The registry acts as an injection barrier. Methods like `resolveTarget(String target)` strictly validate that query or indexing requests resolve only to an approved, registered family. Unregistered or arbitrary strings (e.g. `_cat`, `.*`, `users`, or arbitrary index names) are immediately rejected with `IllegalArgumentException`.

