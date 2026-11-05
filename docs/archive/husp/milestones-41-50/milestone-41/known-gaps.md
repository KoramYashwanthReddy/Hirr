# HirrApp Unified Search Platform (HUSP) — Module 41 Known Gaps and Technical Debt
## Architectural Boundaries, Deferred Capabilities, and Roadmap Alignment

### 1. Executive Summary

Module 41 strictly focuses on platform administration, search governance, and audit capabilities. In conformance with the 60-module canonical roadmap, several adjacent enterprise search capabilities are intentionally deferred to their assigned future modules.

---

### 2. Documented Gaps & Deferred Modules

| Deferred Capability | Assigned Roadmap Module | Architectural Justification |
|---|---|---|
| **Comprehensive Cross-Role Permission Matrix** | **Module 42: Cross-Role Search Permissions and Tenant Isolation Verification** | End-to-end matrix testing across all 6 enterprise roles (`CANDIDATE`, `INTERVIEWER`, `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`) belongs to Module 42. |
| **Search Result Caching & Invalidation** | **Module 43: Search Caching and Cache Invalidation** | Distributed Redis caching, query hashing, and multi-tenant cache invalidation mechanisms are assigned to Module 43. |
| **GDPR Data Deletion & Privacy Policy Enforcement** | **Module 44: Search Security, Privacy, and Data Deletion** | Right-to-be-forgotten deletion workflows, candidate anonymization, and privacy compliance automation belong to Module 44. |
| **Search Telemetry & Operational Observability** | **Module 45: Search Observability and Operational Monitoring** | OpenTelemetry spans, Prometheus metrics exports, and latency heatmaps belong to Module 45. |
| **Hot/Warm/Cold Storage Tiering & ILM Automation** | **Module 46: Search Disaster Recovery, Backup, and Index Maintenance** | Automatic index rollover, snapshot repositories, and backup orchestration belong to Module 46. |
| **Dynamic Semantic Ranking & AI Features** | **Phase 8 (Modules 51–55)** | All AI and vector search capabilities are excluded from Module 41 in accordance with Section 2 of the prompt. |

---

### 3. Technical Debt & Operational Observations

1. **Audit Storage Eviction**:
   - The current audit trail buffer in `SearchGovernanceAuditService` resides in-memory (`MAX_AUDIT_LOG_ENTRIES = 500`). When the service restarts, in-memory entries are re-initialized. For persistent historical audit retention spanning multi-year compliance horizons, long-term archival to cold storage or PostgreSQL audit tables is planned for the compliance governance phase.
2. **Cluster Health Telemetry**:
   - `OpenSearchHealthIndicator` performs an active ping against configured cluster endpoints. If the external cluster is unreachable, it seamlessly operates via `LocalProjectionSearchEngine`. This fallback is transparent and resilient for development and local testing.

