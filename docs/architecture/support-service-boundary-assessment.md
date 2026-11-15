# HirrApp Enterprise Support Service Boundary Assessment

## 1. Candidate Microservices Mapping & Classification

| Candidate Service ID | Candidate Service Name | Classification | Included Bounded Contexts | Scaling & Deployment Strategy | Primary Storage Boundary |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`SVC-SUPPORT-CORE`** | Support Ticket & Core Lifecycle Service | `PROPOSED_COMBINED_SERVICE` | `CTX-TICKET-CORE`, `CTX-CONVERSATIONS`, `CTX-SLA-ENGINE`, `CTX-TECH-PROBLEM`, `CTX-BILLING-SUPPORT` | High cohesion, horizontal cluster behind API Gateway; avoids distributed commits for core tickets | PostgreSQL partitioned by `company_id` |
| **`SVC-QUEUE-ROUTER`** | Intelligent Queue & Agent Router Service | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-QUEUE-ROUTING` | High memory/CPU routing algorithms; agent presence heartbeat & collision lock coordination | Redis cluster for active queues & locks; PostgreSQL for queue rules |
| **`SVC-KNOWLEDGE-BASE`**| Knowledge Base & Content Delivery Service | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-KNOWLEDGE-BASE` | Read-heavy (99%), public CDN edge cache; decoupled from transactional ticket traffic | PostgreSQL tsvector full-text search + CDN cache |
| **`SVC-TRUST-SAFETY`** | Trust, Safety & Security Investigations | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-TRUST-SAFETY` | Confidential security vault; separate encryption keys; restricted network access | PostgreSQL with column/row-level encryption |
| **`SVC-INCIDENT-MANAGER`**| Major Incident & Status Communications | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-MAJOR-INCIDENTS` | High availability & multi-region resilience; must remain online when core recruitment app is down | Multi-region static / serverless status page |
| **`SVC-SECURITY-AUDIT`**| Security Audit & Privacy Compliance Vault | `PROPOSED_INDEPENDENT_SERVICE` | `CTX-AUDIT-PRIVACY` | Append-only compliance stream; transactional outbox consumer; DLP PII masking | Append-only PostgreSQL tables with restricted UPDATE/DELETE |

---

## 2. Shared Platform Subsystems Reused Directly

1. **Identity & JWT Subsystem (`EXISTING_SERVICE_TO_REUSE`):**
   - HirrApp's existing `com.hyrrapp.modules.auth` provides user principals, role hierarchies, and JWT validation. The support system references `hyrr_users.id` rather than duplicating user directories.
2. **Billing Ledger & Subscriptions (`EXISTING_SERVICE_TO_REUSE`):**
   - `com.hyrrapp.modules.billing` maintains authoritative invoices, subscriptions, and payment gateways. `CTX-BILLING-SUPPORT` issues adjustment requests with dual-control governance.
3. **Company & Tenancy Subsystem (`EXISTING_SERVICE_TO_REUSE`):**
   - Authoritative company ownership and member roles (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`) remain in `com.hyrrapp.modules.company`.

