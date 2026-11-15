# HirrApp Enterprise Support Service Responsibility & Dependency Matrix

## 1. Master Service Inventory

The support system architecture comprises **9 services** (3 existing verified platform services and 6 proposed support services):

| Service ID | Service Name | Implementation Classification | Owning Bounded Context | Deployment Unit | Implementation Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`SVC-SUPPORT-CORE`** | Support Ticket & Core Lifecycle Service | `PROPOSED_COMBINED_SERVICE` | `CTX-TICKET-CORE` | Modular Spring Boot Monolith (Initial) -> Target Independent Deployable | `SPECIFIED_AND_MAPPED` |
| **`SVC-QUEUE-ROUTER`** | Intelligent Queue & Agent Router Service | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-QUEUE-ROUTING` | Independent Spring Boot Service + Redis Cluster | `SPECIFIED_AND_MAPPED` |
| **`SVC-KNOWLEDGE-BASE`**| Knowledge Base & Content Delivery Service | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-KNOWLEDGE-BASE` | Independent Spring Boot Service + Edge CDN | `SPECIFIED_AND_MAPPED` |
| **`SVC-TRUST-SAFETY`** | Trust, Safety & Security Investigations | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-TRUST-SAFETY` | Isolated Spring Boot Service + Dedicated Schema | `SPECIFIED_AND_MAPPED` |
| **`SVC-INCIDENT-MANAGER`**| Major Incident & Status Communications | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-MAJOR-INCIDENTS` | Multi-Region Independent Service / Status Portal | `SPECIFIED_AND_MAPPED` |
| **`SVC-SECURITY-AUDIT`**| Security Audit, Privacy & Compliance Vault | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-AUDIT-PRIVACY` | Append-Only Service + Compliance Data Vault | `SPECIFIED_AND_MAPPED` |
| **`SVC-HIRRAPP-AUTH`** | Identity & Authentication Subsystem | `EXISTING_SERVICE_TO_REUSE` | `CTX-HIRRAPP-CORE` | Existing `com.hyrrapp.modules.auth` | `VERIFIED_EXISTING` |
| **`SVC-HIRRAPP-COMPANY`**| Company & Membership Subsystem | `EXISTING_SERVICE_TO_REUSE` | `CTX-HIRRAPP-CORE` | Existing `com.hyrrapp.modules.company` | `VERIFIED_EXISTING` |
| **`SVC-HIRRAPP-BILLING`**| Billing, Invoicing & Subscriptions Subsystem | `EXISTING_SERVICE_TO_REUSE` | `CTX-HIRRAPP-CORE` | Existing `com.hyrrapp.modules.billing` | `VERIFIED_EXISTING` |

---

## 2. Responsibilities and Explicit Exclusions

### A. SVC-SUPPORT-CORE
- **Owns:** Authoritative ticket IDs, 14-state lifecycle state machine, company tenant data partitioning, chronological conversation timelines, internal agent notes, SLA timers, and diagnostic case links.
- **Explicit Exclusions:** Must NOT own financial transactions, invoices, or credit card charges; must NOT directly rewrite subscription entitlements; must NOT modify private database tables of `hyrr_users` or `companies`.

### B. SVC-QUEUE-ROUTER
- **Owns:** Queue definitions, skill matching algorithms, agent presence heartbeats, real-time load distribution, and concurrent ticket edit collision locks.
- **Explicit Exclusions:** Must NOT mutate ticket status directly; must NOT manage user credentials.

### C. SVC-TRUST-SAFETY
- **Owns:** Confidential fraud investigations, evidence cryptographic hashes, restricted security vaults, and company account holds.
- **Explicit Exclusions:** Must NOT perform routine customer support ticketing; must NOT expose investigation cases in general support agent searches or analytics dashboards.

### D. SVC-SECURITY-AUDIT
- **Owns:** Immutable security audit logs, PII redaction/DLP scanning, GDPR/CCPA export and right-to-be-forgotten purges.
- **Explicit Exclusions:** Must NOT allow UPDATE or DELETE operations on audit tables; must NOT replace operational reporting.

---

## 3. Directed Service Dependencies & Failure Handling

```
[SVC-SUPPORT-CORE] ----(Shared Capability: JWT Auth)----> [SVC-HIRRAPP-AUTH]
[SVC-SUPPORT-CORE] ----(Sync REST: Tenancy Check)-------> [SVC-HIRRAPP-COMPANY]
[SVC-SUPPORT-CORE] ----(Async Event: Ticket Intake)-----> [SVC-QUEUE-ROUTER]
[SVC-QUEUE-ROUTER] ----(Async Event: Assign Ticket)-----> [SVC-SUPPORT-CORE]
[SVC-SUPPORT-CORE] ----(Sync REST: Refund Approvals)----> [SVC-HIRRAPP-BILLING]
[SVC-SUPPORT-CORE] ----(Async Outbox Event Stream)------> [SVC-SECURITY-AUDIT]
[SVC-TRUST-SAFETY] ----(Async Outbox Event Stream)------> [SVC-SECURITY-AUDIT]
[SVC-INCIDENT-MGR] ----(Sync REST: Surge Link/Resolve)--> [SVC-SUPPORT-CORE]
```

### Circular Dependency Audit
- **Verification Result:** Zero circular synchronous API dependencies.
- **Bi-Directional Decoupling:** The dependency between `SVC-SUPPORT-CORE` (ticket creation) and `SVC-QUEUE-ROUTER` (ticket assignment) is 100% event-driven via asynchronous messaging (`support.ticket.submitted` -> `support.ticket.assigned`), eliminating distributed deadlock and network call cycles.

