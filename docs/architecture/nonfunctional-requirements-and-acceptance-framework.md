# HirrApp Enterprise Support Non-Functional Requirements & Acceptance Framework

## 1. Non-Functional Requirements (NFR) Catalog

| NFR ID | Quality Attribute | Priority | Status | Acceptance Threshold | Measurement & Verification Method |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`SUP-NFR-0001`** | Performance | `P1` | `APPROVED` | p95 < 250ms for reads; p95 < 500ms for writes | k6 load test simulating 500 concurrent users against ticket API |
| **`SUP-NFR-0002`** | Reliability & Durability | `P0` | `APPROVED` | 100% event durability; 0 lost events | Chaos test injecting broker failure; outbox table buffers events |
| **`SUP-NFR-0003`** | Security | `P0` | `APPROVED` | 0 cross-tenant data leaks; IDOR immunity | Automated integration test asserting HTTP 403/404 on mismatched company_id |
| **`SUP-NFR-0004`** | Privacy & Compliance | `P0` | `APPROVED` | 100% masking of PANs, SSNs, and IDs | Unit tests asserting DLP regex masks sensitive data with [REDACTED_PII] |
| **`SUP-NFR-0005`** | Availability | `P1` | `APPROVED` | 99.99% emergency status portal uptime | Multi-region failover drill simulating primary cluster shutdown |
| **`SUP-NFR-0006`** | Usability & Accessibility| `P2` | `APPROVED` | View switching latency < 100ms; WCAG 2.1 AA | Node.js DOM test asserting keyboard navigation and accessible focus outlines |

---

## 2. Reusable Module Acceptance Framework

Every module in the 120-module roadmap is governed by standardized acceptance criteria:
- **Status States:** `PASS`, `FAIL`, `BLOCKED`, `NOT_VERIFIED`, `IN_PROGRESS`, `NOT_STARTED`.
- **Release-Blocking Rules:**
  1. Any failure in tenant data isolation (cross-company data exposure) immediately blocks release.
  2. Any unhandled financial mutation without dual-control sign-off blocks release.
  3. Any broken backward-compatible API or failing regression test blocks release.
  4. Falsified or unverified test claims immediately fail acceptance.

---

## 3. Phase 1 Consolidation Review

Phase 1 (Architecture Discovery & Service Boundaries) encompasses Modules 1–5:

| Module # | Module Name | Scope & Deliverables | Status | Evidence |
| :--- | :--- | :--- | :--- | :--- |
| **Mod 1** | Repository Audit & Baseline | Real technology audit, baseline metrics, Support Audit Dashboard | **PASS** | 16 backend tests passed, 5 frontend tests passed |
| **Mod 2** | Requirements & Workflows | Requirements spec, 14-state lifecycle, RBAC matrix, Requirements UI | **PASS** | 14 backend tests passed, 5 frontend tests passed |
| **Mod 3** | Domain Decomposition & Bounded Contexts | 10 Bounded Contexts, 6 Candidate Services, Domain Events, Explorer UI | **PASS** | 9 backend tests passed, 5 frontend tests passed |
| **Mod 4** | Responsibility & Dependency Matrix | 9 Master Services, directed dependencies, zero cycles, Matrix UI | **PASS** | 10 backend tests passed, 5 frontend tests passed |
| **Mod 5** | ADRs, NFRs & Acceptance Criteria | 6 ADRs, 6 NFRs, Module Acceptance framework, Governance Center UI | **PASS** | 10 backend tests passed, 5 frontend tests passed |

**Phase 1 Gate Status:** **PASSED**. The architectural baseline for the HirrApp Enterprise Support System is complete, consistent, and ready for Phase 2.

