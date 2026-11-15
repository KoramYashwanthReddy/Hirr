# HirrApp Enterprise Support Domain Decomposition & Bounded Contexts

## 1. Domain Discovery Overview

Using Domain-Driven Design (DDD) principles, the HirrApp Enterprise Support platform is decomposed into cohesive business bounded contexts. This architecture decouples core support case workflows from specialist domains (billing disputes, fraud investigations, technical problem diagnostics) while preserving integration with authoritative HirrApp entities (users, companies, subscriptions).

---

## 2. Core Support Bounded Contexts

### CTX-TICKET-CORE: Support Ticket & Case Management
- **Business Purpose:** Central nexus of ticket identity, categorization, priority scoring, lifecycle transitions, and activity auditing.
- **Responsibilities:**
  - Enforce the 14-state ticket finite state machine (SUBMITTED -> TRIAGED -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED, etc.).
  - Enforce tenant-level company isolation (`company_id`).
  - Maintain audit trail of state transitions.
- **Explicit Exclusions:** Internal conversation rendering, real-time agent presence tracking, financial transaction processing.
- **Owned Data:** `support_tickets`, `ticket_status_history`, `ticket_tags`.
- **Referenced Data:** `hyrr_users.id`, `companies.id`, `job_applications.id`.
- **Candidate Service Mapping:** `SVC-SUPPORT-CORE` (`PROPOSED_COMBINED_SERVICE`).
- **Relevant Modules:** Modules 21, 22, 23, 24, 25.

### CTX-CONVERSATIONS: Support Conversation & Collaboration
- **Business Purpose:** Multi-party chronological messaging timeline, distinction of customer-facing responses vs internal agent notes, and secure attachment access.
- **Responsibilities:**
  - Preserve immutable message history.
  - Visually and structurally segregate internal notes from customer messages.
  - Coordinate short-lived (15 min) presigned attachment URLs.
- **Explicit Exclusions:** Ticket lifecycle state management, antivirus engine execution.
- **Owned Data:** `support_conversations`, `support_messages`, `support_attachment_metadata`.
- **Candidate Service Mapping:** `SVC-SUPPORT-CORE` (`PROPOSED_COMBINED_SERVICE`).
- **Relevant Modules:** Modules 41-50.

### CTX-QUEUE-ROUTING: Queue Management & Intelligent Work Distribution
- **Business Purpose:** Real-time queue allocation, agent skill matching, workload rebalancing, and concurrent collision detection.
- **Responsibilities:**
  - Route incoming tickets according to queue criteria (Candidate Helpdesk, Recruiter Priority, Tier 2 Tech).
  - Detect agent collision when multiple agents open the same case.
  - Track agent active caseload and reassign upon inactivity.
- **Explicit Exclusions:** Customer ticket creation forms, agent credentials.
- **Owned Data:** `support_queues`, `queue_memberships`, `agent_workload_state`.
- **Candidate Service Mapping:** `SVC-QUEUE-ROUTER` (`PROPOSED_INDEPENDENT_SERVICE`).
- **Relevant Modules:** Modules 31-40.

### CTX-SLA-ENGINE: Service Level Agreements & Automated Escalation
- **Business Purpose:** Computing response and resolution deadlines based on company subscription tiers and active business hours.
- **Responsibilities:**
  - Compute active business hours (excluding weekend/holiday and `WAITING_ON_CUSTOMER` pause).
  - Fire `support.sla.breach_warning` at 75% elapsed SLA.
  - Fire `support.sla.breached` and trigger automatic supervisor escalation.
- **Explicit Exclusions:** Human queue assignment, outbound notifications.
- **Owned Data:** `support_sla_policies`, `ticket_sla_clocks`, `sla_escalation_records`.
- **Candidate Service Mapping:** `SVC-SUPPORT-CORE` (`PROPOSED_COMBINED_SERVICE`).
- **Relevant Modules:** Modules 51-55.

---

## 3. Specialist & Cross-Cutting Bounded Contexts

### CTX-KNOWLEDGE-BASE: Knowledge Base & Deflection CMS
- **Business Purpose:** Public and role-gated help articles, full-text search, and automated ticket deflection.
- **Candidate Service:** `SVC-KNOWLEDGE-BASE` (`PROPOSED_INDEPENDENT_SERVICE`).
- **Characteristics:** Read-heavy (99%), edge-cached, role-aware visibility.

### CTX-BILLING-SUPPORT: Billing Support & Refund Governance
- **Business Purpose:** Handling subscription disputes and refund requests without owning the financial ledger.
- **Candidate Service:** `SVC-SUPPORT-CORE` (`EXISTING_COMPONENT_TO_EXTEND`).
- **Governance:** Enforces dual-control signoff (Lead/Admin) for adjustments > $250.

### CTX-TRUST-SAFETY: Recruitment Fraud & Security Investigations
- **Business Purpose:** Cryptographically isolated investigations of fake recruiter profiles, fee extortion, and candidate harassment.
- **Candidate Service:** `SVC-TRUST-SAFETY` (`PROPOSED_INDEPENDENT_SERVICE`).
- **Security:** Strict restricted-case access; completely invisible to Tier 1 support agents.

### CTX-MAJOR-INCIDENTS: Major Platform Incident Management
- **Business Purpose:** P1 outage declaration, system status communications, and bulk customer ticket resolution.
- **Candidate Service:** `SVC-INCIDENT-MANAGER` (`PROPOSED_INDEPENDENT_SERVICE`).
- **Resilience:** Multi-region deployment independent of primary application cluster.

### CTX-AUDIT-PRIVACY: Security Audit & Compliance Vault
- **Business Purpose:** Append-only tamper-evident audit records, PII/DLP masking, and GDPR right-to-be-forgotten coordination.
- **Candidate Service:** `SVC-SECURITY-AUDIT` (`PROPOSED_INDEPENDENT_SERVICE`).
- **Integrity:** Write-only grants for operational services; immutable log records.

