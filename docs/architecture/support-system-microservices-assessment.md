# HirrApp Enterprise Support System — Microservices Architecture Assessment

**Document ID:** `ARCH-SUP-001`  
**Module:** Module 01 — Support System Repository Audit & Architecture Assessment  
**Author:** Microservices Architect, Principal Software Architect, Database Architect  
**Date:** 2026-11-13  
**Status:** ARCHITECTURE ASSESSMENT APPROVED

---

## 1. Context and Architectural Strategy

The HirrApp Enterprise Support System roadmap defines 120 modules across 24 phases. A fundamental architectural question addressed in Module 1 is whether each support domain capability warrants an independently deployed microservice, or whether a modular monolith pattern should be maintained during the foundation phases.

### Core Recommendation: Modular Monolith First
Premature decomposition of the support system into 21 independent microservices would introduce substantial distributed systems complexity:
- Distributed transactions across billing, user identity, and support cases.
- Transactional outbox table bloat and dual-write inconsistency risks.
- Inter-service network latency and serialization overhead.
- Operational infrastructure costs (separate Kubernetes pods, service meshes, database connection pools).

**Architectural Decision:** Implement the Support System as a cohesive, modular bounded context within `com.hyrrapp.modules.support` in the core Spring Boot application, backed by dedicated PostgreSQL tables with explicit tenant isolation. Only high-throughput, independently scalable sub-domains (e.g., Live Chat WebSockets or High-Volume Notification Dispatch) should be evaluated for microservice extraction into `services/` during later roadmap phases.

---

## 2. Bounded Contexts & Candidate Domain Matrix

The 21 candidate support capabilities are evaluated below across bounded context, data ownership, integration style, and deployment rationale:

| Domain Context | Bounded Context Responsibility | Owned Data / Tables | Primary Interactions | Recommended Deployment Shape | Rationale for Shape |
|---|---|---|---|---|---|
| **1. Ticket Management** | Ticket lifecycle, status state machine, priority, tenant scoping | `support_tickets`, `ticket_categories`, `ticket_audits` | Synchronous REST / Internal service calls | **Modular Monolith** (`com.hyrrapp.modules.support.ticket`) | High cohesion with core tenant context; avoids distributed joins. |
| **2. Conversations & Attachments** | Threaded messaging, staff private notes, attachment virus scan metadata | `support_conversations`, `support_messages`, `support_attachments` | Synchronous REST + Object Storage (S3/local) | **Modular Monolith** | Shared transaction boundary with ticket status updates. |
| **3. Queue & Assignment** | Agent routing, skills-based dispatch, agent workload & availability | `support_queues`, `queue_members`, `agent_availability` | In-memory / DB state | **Modular Monolith** | Agent identity tied to core `users` and `roles`. |
| **4. SLA Management** | Response/resolution timers, business hour calendar, breach triggers | `support_sla_policies`, `support_sla_trackers` | Scheduled background evaluator | **Modular Monolith** | Directly reads ticket timestamps; publishes breach events. |
| **5. Escalation Management** | Multi-tier escalation workflows, manager reassignments | `support_escalations`, `escalation_audits` | Asynchronous Events | **Modular Monolith** | Triggered by SLA breach alerts or manual operator action. |
| **6. Customer Support Experience** | Role-aware ticket creation portals for Candidates, Recruiters, and Admins | Read-only aggregates over tickets & KB | Synchronous REST | **Modular Monolith** | Reuses role-based workspaces (`frontend/app/*`). |
| **7. Live Chat** | Real-time chat sessions, agent presence, typing indicators | `support_chat_sessions`, `chat_messages` | WebSocket / STOMP + Redis pub/sub | **Candidate Microservice** (Phase 12+) | High concurrent persistent connections; independent memory scaling. |
| **8. Knowledge Base & Self-Service** | Public and tenant-specific help articles, FAQs, category hierarchy | `support_kb_articles`, `kb_categories`, `kb_feedback` | Read-heavy REST + Full-text search | **Modular Monolith** (Search via OpenSearch) | Low transactional write volume; high read cacheability. |
| **9. Technical Support** | Diagnostic bundles, stack trace redaction, reproduction links | `support_tech_diagnostics`, `reproduction_cases` | Synchronous REST | **Modular Monolith** | Integrates with core Actuator and error logs. |
| **10. Billing Support Cases** | Invoice disputes, credit refunds, subscription compensation | `support_billing_cases`, `billing_dispute_audits` | Synchronous API to `BillingService` | **Modular Monolith** | Must enforce double-entry ledger invariants via Billing API. |
| **11. Trust & Safety Investigations** | Unified case management for fake jobs, applicant fraud, scam reports | `trust_safety_cases`, `evidence_items`, `case_sanctions` | Internal calls to `FraudQueue` & `Anomaly` | **Modular Monolith** | Consolidates existing fraud packages without cross-service calls. |
| **12. Major Incident Management** | Platform outage coordination, status page updates, postmortems | `support_incidents`, `incident_updates`, `postmortems` | REST + Outbound Webhooks | **Modular Monolith** | Mission-critical; must not depend on complex service mesh. |
| **13. Customer Success Management** | Tenant health scores, onboarding check-ins, retention signals | `customer_health_scores`, `success_milestones` | Scheduled analytical batch | **Modular Monolith** | Aggregates hiring metrics and application volumes. |
| **14. Support Quality Assurance** | Ticket audit scoring, CSAT survey responses, agent scorecards | `support_qa_audits`, `csat_surveys`, `agent_scorecards` | Asynchronous Events | **Modular Monolith** | Post-resolution asynchronous review process. |
| **15. AI-Assisted Support** | Ticket classification, reply drafts, sentiment analysis | Read-only vector embeddings & model caches | Outbound Async API (Gemini/OpenAI) | **Modular Monolith** | Facade over LLM APIs with timeout and fallback protection. |
| **16. Workflow Automation** | Trigger-action rules (e.g., auto-close inactive tickets) | `support_rules`, `workflow_executions` | Scheduled background worker | **Modular Monolith** | Reuses existing `automation` scheduling primitives. |
| **17. Notifications & Integrations** | Email notifications, Slack/Teams webhooks, SMS alerts | `support_notification_log` | Asynchronous Event via `NotificationService` | **Service Reactor Reuse** (`hyrrapp-notification-service`) | Reuses existing email dispatch and notification pipelines. |
| **18. Support Analytics & BI** | Resolution times, SLA compliance rates, volume trends | Read-model projection tables | Periodic aggregate rollups | **Modular Monolith** | Read replicas or analytical views over ticket tables. |
| **19. External CRM Integrations** | Bi-directional sync with Salesforce, Zendesk, or HubSpot | `support_integration_mappings`, `sync_checkpoints` | Outbound REST / Webhooks | **Modular Monolith** | Reuses existing integration framework in `modules/integration`. |
| **20. Support Administration** | Team hierarchy, business hours, role permissions | `support_team_configs`, `business_hour_schedules` | Synchronous REST | **Modular Monolith** | Restricted to `ADMIN` and `SUPER_ADMIN`. |
| **21. Support Audit & Privacy** | Repository audits (Module 1), GDPR subject access, data retention | `support_audit_runs`, `support_audit_findings` | Synchronous REST | **Modular Monolith** (`com.hyrrapp.modules.support.audit`) | Implemented in Module 1 with persistent database audit logs. |

---

## 3. Service Dependency Map

```mermaid
flowchart TD
    Client[Browser Workspaces / Mobile Client] --> Edge[Spring Security / Gateway Header Filter]
    
    subgraph CoreBackend["HirrApp Core Application (Modular Monolith)"]
        Edge --> AuthModule[Auth & Role Entity]
        Edge --> SupportAudit[Support Audit Module - Module 1]
        Edge --> SupportCore[Future Support Ticket & Conversation Engine]
        
        SupportCore --> TenantContext[Company & Tenant Filter]
        SupportCore --> NotificationAdapter[Internal Event Publisher]
        SupportCore --> BillingAdapter[Internal Billing Ledger API]
        SupportCore --> TrustSafetyAdapter[Fraud Queue & Anomaly Ingestion]
        
        SupportAudit --> AuditRepo[(support_audit_runs & findings)]
        SupportCore --> SupportDB[(PostgreSQL - support_* tables)]
    end
    
    subgraph SharedInfra["Shared Infrastructure"]
        NotificationAdapter -. Async Event .-> NotifService[Existing Notification Engine]
        BillingAdapter -. Transactional API .-> BillingEngine[Existing Double-Entry Ledger]
        TrustSafetyAdapter -. Signal Read .-> FraudEngines[Existing Fraud Rings & Anomaly Services]
    end
```

### Dependency Rules:
1. **Strict Data Isolation:** Support domain tables are owned exclusively by `com.hyrrapp.modules.support`. Other modules may only interact with support through published interfaces or events.
2. **No Direct Schema Mutation:** The support domain must never execute raw SQL updates or write directly to billing (`billing_ledger_transactions`) or authentication (`users`, `roles`) tables. All financial or identity adjustments must occur via authorized service APIs.
3. **Synchronous Boundary Avoidance:** External communications (email delivery, webhook dispatch) must be decoupled using asynchronous events to prevent external network latency from blocking ticket mutations.

---

## 4. Data Ownership & Isolation Model

| Entity Domain | Owning Bounded Context | Table Names | Access Policy for Other Modules |
|---|---|---|---|
| **Support Audit (Mod 1)** | Support Audit Subsystem | `support_audit_runs`, `support_audit_findings` | Read-only for authorized administrative controllers |
| **Support Tickets** | Support Ticket Domain | `support_tickets`, `support_ticket_audits` | Read/Write only via `SupportTicketService` |
| **Conversations** | Support Messaging Domain | `support_conversations`, `support_messages` | Read/Write only via `SupportConversationService` |
| **Knowledge Base** | Support Content Domain | `support_kb_articles`, `support_kb_categories` | Public read; Admin write |
| **Identity & Users** | Core Auth & User Domain | `users`, `roles`, `profiles` | Read-only reference by Support (`userId`) |
| **Company & Tenant** | Core Company Domain | `companies`, `company_members` | Read-only tenant validation by Support (`companyId`) |
| **Billing & Credits** | Billing Domain | `billing_invoices`, `hirr_credit_wallets` | Compensating credit requests via `BillingService` API |

---

## 5. Architectural Decision Records (ADRs)

### ADR-SUP-001: Architectural Pattern for Support System Foundation
- **Status:** APPROVED
- **Context:** HirrApp has a large, established monolithic Spring Boot core and a Maven reactor with 15 submodules that currently share a single PostgreSQL database in Compose.
- **Decision:** Build the Support System starting with Module 1 as a **Modular Monolith** in package `com.hyrrapp.modules.support`.
- **Consequences:** Eliminates distributed transaction risks, simplifies rollback and deployment, and maintains zero runtime overhead while enforcing strict package-level bounded contexts.
- **Revisit Conditions:** High-volume realtime chat connections exceeding single-node Tomcat capacity, or independent PCI/HIPAA compliance requirements for dedicated support data centers.

### ADR-SUP-002: Role Expansion and Authorization Strategy
- **Status:** APPROVED
- **Context:** 10 specialized support roles (e.g. `SUPPORT_ADMIN`, `SUPPORT_AGENT`) are proposed in the roadmap but do not yet exist in `com.hyrrapp.modules.auth.entity.Role`.
- **Decision:** For Module 1, protect audit endpoints using existing `ADMIN` and `SUPER_ADMIN` roles. Document the required role additions for Phase 2 without mutating the `Role` enum prematurely or granting unverified permissions to existing users.
- **Consequences:** Preserves authentication stability and prevents regression across existing user sessions.

### ADR-SUP-003: Database Migration Alignment
- **Status:** APPROVED
- **Context:** The repository does not use Flyway; it initializes `classpath:db/schema.sql` with delimiter `^^^` and runs Hibernate validation.
- **Decision:** All new DDL for the support system must be dual-recorded in `src/main/resources/db/manual/` as versioned SQL (starting with `V228_1`) and appended to `schema.sql`.
- **Consequences:** Ensures clean installation scripts, developer local bootstrap, and Hibernate entity validation remain in permanent synchronization.

