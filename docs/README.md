# HirrApp Architecture & Technical Documentation Directory

Welcome to the central technical documentation repository for **HirrApp — Smart Recruitment, Candidate Profiles & Enterprise Job Management Platform**.

All architecture specifications, module audit logs, domain design documents, API contracts, deployment runbooks, and implementation reports are organized into standardized domain subsystems under this directory.

---

## Master Subsystem Index

| Domain Subsystem | Directory | Scope & Description | Key Assets & Modules |
|:---|:---|:---|:---|
| **Profiles Platform** | [`profiles/`](profiles/) | Canonical personal profile, professional portfolio, candidate dashboard, experiences, education, certifications, company branding, multi-tenant privacy, and RBAC. | Modules 01–20 Completed<br>Roadmap: Modules 21–28<br>See [`profiles/README.md`](profiles/README.md) |
| **Subscription & Billing** | [`subscription/`](subscription/) | Commercial billing, plans, quotas, add-ons, payments, Razorpay gateway integration, invoices, outbox events, reconciliation, fraud, and tamper-evident audit. | Modules 01–55 Completed<br>Comprehensive Audit Report<br>Production Readiness Report |
| **Recommendation Engine** | [`recommendation-engine/`](recommendation-engine/) | Candidate-job semantic matching, vector scoring, graph traversal, caching, ranking telemetry, Grafana observability dashboards, and ML inference pipelines. | Modules 01–40 Completed<br>Engine Audit Report<br>Grafana Production Dashboard |
| **Company Verification** | [`company-verification/`](company-verification/) | Statutory verification, business registration, stage-gate workflow state machines, document validation, anti-self-approval rules, and telemetry. | Modules 01–04, 21, 29<br>Operational Runbooks<br>Migration Scripts |
| **Calendar & Scheduling** | [`calendar/`](calendar/) | Event scheduling, recurrence rules, Google/Outlook sync, conflict reconciliation, operational health indicators, and reminder queues. | Modules 18–21<br>Calendar Runbooks & Release Signoffs |
| **Integrations & Webhooks** | [`integrations/`](integrations/) | Webhook delivery engine, retry/dead-letter queues, event bus triggers, external ATS/recruitment sync, calendar/productivity providers, and developer portal. | 19 System Specifications<br>Resilience & Hardening Guides |
| **Platform & Operations** | [`platform/`](platform/) | Infrastructure, Docker deployment, production checklists, backup & disaster recovery, identity/SSO, security hardening, and product ratings. | Production Guides & Runbooks<br>Product Architecture Rating |

---

## Detailed Directory Breakdown

### 1. Candidate & Company Profiles (`docs/profiles/`)
- **Location:** [`docs/profiles/`](profiles/)
- **Index:** [`docs/profiles/README.md`](profiles/README.md)
- **Domain Responsibilities:**
  - Candidate profile dashboard, profile completeness evaluation, and professional profile editor.
  - User identity, personal info, work experience, education, skills, projects, certifications, and uploaded resumes/documents.
  - Company canonical profiles, employer branding, media banners, and career pages.
  - Section-level visibility permissions, privacy controls, consent management, and GDPR compliance.

### 2. Subscription & Billing Platform (`docs/subscription/`)
- **Location:** [`docs/subscription/`](subscription/)
- **Domain Responsibilities:**
  - Modules 01 through 55 domain specifications, covering checkout state machines, proration, contract lifecycles, and usage quotas.
  - `SUBSCRIPTION_PRODUCTION_READINESS_REPORT.md`: Comprehensive enterprise production readiness, financial invariants, and security release report.
  - `HIRRAPP_SUBSCRIPTION_MODULE_COMPLETE_AUDIT.md`: Complete audit of all commercial subscription and payment flows.
  - `subscription-module-registry.json`: Machine-readable registry of all modules and their metadata.

### 3. Recommendation Engine (`docs/recommendation-engine/`)
- **Location:** [`docs/recommendation-engine/`](recommendation-engine/)
- **Domain Responsibilities:**
  - Modules 01 through 40 covering indexing, scoring matrices, caching, and inference.
  - Observability telemetry and Grafana dashboard (`grafana-recommendation-dashboard.json`).
  - Performance reports, throughput benchmarks, and deployment verification documentation.
  - `HIRRAPP_RECOMMENDATION_MODULE_AUDIT.md`: System audit of recommendation pipeline.

### 4. Company Verification & Onboarding (`docs/company-verification/`)
- **Location:** [`docs/company-verification/`](company-verification/)
- **Domain Responsibilities:**
  - Module 1: Architecture Audit, ERD, and Data Dictionary.
  - Module 2: State Transition Matrix, Stage Prerequisite Rules, and API Contracts.
  - Module 3: Entity Reuse Matrix, DB Schema Overview, and Concurrency Controls.
  - Module 4: API Contracts & Implementation Handoff.
  - Module 21: Database Migration & Notification Email Idempotency.
  - Module 29: Observability, Health Indicators, and Micrometer Telemetry.
  - Operational runbooks and risk registries.

### 5. Calendar & Scheduling System (`docs/calendar/`)
- **Location:** [`docs/calendar/`](calendar/)
- **Domain Responsibilities:**
  - Module 18: Acceptance and Release Signoff.
  - Module 19: Advanced Views and Personalization.
  - Module 20: Advanced Recurring Events and Scheduling Rules.
  - Module 21: Sync and Conflict Reconciliation.
  - Calendar operational diagnostics, Actuator subsystem health, and reminder retry runbooks.

### 6. Integrations, Webhooks & APIs (`docs/integrations/`)
- **Location:** [`docs/integrations/`](integrations/)
- **Domain Responsibilities:**
  - Webhook endpoint lifecycle, HMAC signature verification, retry backoff, and dead-letter queues.
  - Recruitment ATS data synchronization and conflict resolution.
  - Productivity provider integrations (Google Workspace, Microsoft 365).
  - External AI analytics connectors and internal event bus trigger architecture.

### 7. Platform Architecture, Security & Operations (`docs/platform/`)
- **Location:** [`docs/platform/`](platform/)
- **Domain Responsibilities:**
  - `deployment.md`: Docker build, Docker Compose, and environment initialization.
  - `configuration.md`: Spring Boot profiles, datasource configuration, and secret management.
  - `security.md`: Security headers, stateless JWT authentication, and RBAC policies.
  - `identity.md`: OIDC Authorization Code flow, PKCE, and SSO federation.
  - `operations-runbook.md`: Diagnostic endpoints, Actuator probes, and telemetry.
  - `backup-recovery.md`: PostgreSQL WAL continuous archiving and RPO/RTO targets.
  - `HIRRAPP_COMPLETE_APPLICATION_PRODUCT_RATING.md`: Product architectural rating and enterprise maturity scorecard.

---

## Repository Documentation Standards

To keep the codebase maintainable and clutter-free:
1. **Never place domain documentation or implementation markdown in the project root.** Only repository-level files (`README.md`, `HELP.md`) belong in the root.
2. **Never create `docs` folders inside `src/main/resources/`.** All documentation must live in `docs/` organized under the relevant domain directory.
3. **Use the appropriate domain directory** (`profiles/`, `subscription/`, `recommendation-engine/`, `company-verification/`, `calendar/`, `integrations/`, or `platform/`) when contributing new documentation or implementation reports.
