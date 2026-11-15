# HirrApp Enterprise Support Architecture Decision Records (ADR) Register

## 1. ADR Governance Policy

All architectural choices for the HirrApp Enterprise Support platform are documented as immutable Architecture Decision Records (ADRs).
- **Decision Lifecycle:** `PROPOSED` -> `UNDER_REVIEW` -> `ACCEPTED` (or `REJECTED` / `DEFERRED` / `SUPERSEDED`).
- **Supersession Rule:** When a decision is revised, the original record retains its history with status `SUPERSEDED` and an explicit link to the superseding ADR.

---

## 2. Active ADR Register

### ADR-0001: Initial In-Process Modular Monolith Strategy for Support Core
- **Status:** `ACCEPTED`
- **Owner:** Principal Enterprise Architect
- **Category:** Service Boundaries & Deployment
- **Problem Statement:** Premature physical microservice extraction introduces network overhead, distributed transactions (2PC), and deployment complexity before domain entities stabilize.
- **Decision:** Implement `CTX-TICKET-CORE`, `CTX-CONVERSATIONS`, `CTX-SLA-ENGINE`, and `CTX-TECH-PROBLEM` inside the primary Spring Boot application using strict package-level decoupling and module boundaries. Defer physical container extraction until independent scaling demands require it.
- **Consequences:** Low operational overhead; simplified integration tests; requires strict package visibility rules to prevent leaking domain models.

### ADR-0002: Transactional Outbox Pattern for Zero-Loss Domain Events
- **Status:** `ACCEPTED`
- **Owner:** Distributed Systems Engineer
- **Category:** Event-Driven Communication
- **Problem Statement:** Dual-write inconsistency between PostgreSQL database transactions and message brokers during server crashes.
- **Decision:** All domain events (`support.ticket.submitted`, `support.sla.breached`, `support.ticket.assigned`) persist into a local PostgreSQL transactional outbox table within the same ACID transaction as the entity state mutation. An asynchronous dispatcher publishes buffered events to Redis/Kafka.
- **Consequences:** Guaranteed at-least-once event delivery; event consumers must enforce idempotency keys.

### ADR-0003: Strict Multi-Tenant Company Partitioning and IDOR Prevention
- **Status:** `ACCEPTED`
- **Owner:** Application Security Architect
- **Category:** Tenant Isolation & Security
- **Problem Statement:** Customers and recruiters from competing companies must never view or search each other's support tickets or attachment uploads.
- **Decision:** Every database query for company-scoped accounts must enforce `WHERE company_id = :currentCompanyId` verified against the authenticated JWT `UserPrincipal`. Insecure Direct Object Reference (IDOR) attempts return HTTP 403 or 404.
- **Consequences:** Multi-tenant security guarantee; zero cross-tenant data leaks.

### ADR-0004: Dual-Control Governance for Financial Refund Approvals
- **Status:** `ACCEPTED`
- **Owner:** Database & Security Architect
- **Category:** Financial Authority & Compliance
- **Problem Statement:** Direct agent refunds without separation of duties risk revenue leakage and financial fraud.
- **Decision:** Support Tier 1 agents cannot execute refunds. Billing Specialists may approve adjustments up to $250. Adjustments > $250 require dual-control sign-off from a Support Lead or Super Admin. Authoritative financial transactions remain in `com.hyrrapp.modules.billing`.
- **Consequences:** Separation of duties; every adjustment logs financial transaction IDs and justification memos.

### ADR-0005: Isolated Cryptographic Security Vault for Trust & Safety Investigations
- **Status:** `ACCEPTED`
- **Owner:** Application Security Architect
- **Category:** Confidential Security & Compliance
- **Problem Statement:** Sensitive investigations into recruitment scams, fake employers, and harassment must be hidden from regular support agents.
- **Decision:** `SVC-TRUST-SAFETY` operates in an isolated schema with dedicated encryption keys and restricted RBAC. Only `ROLE_TRUST_SAFETY_SPECIALIST` and `ROLE_SUPER_ADMIN` have access.
- **Consequences:** Complete confidentiality; tamper-evident evidence digests.

### ADR-0006: AI Copilot Guardrails and Human-in-the-Loop Decision Authority
- **Status:** `UNDER_REVIEW`
- **Owner:** AI Governance Architect
- **Category:** AI Support & Automated Deflection
- **Problem Statement:** Unsupervised LLM actions risk hallucinatory policy generation, unauthorized refunds, or erroneous candidate rejections.
- **Decision:** AI features (Phase 17) act strictly in an advisory copilot capacity (drafting responses, article suggestions, classification). No financial transaction, account suspension, or ticket closure may occur without human agent review or explicit candidate confirmation.
- **Consequences:** Zero automated liability; maintains human accountability.

