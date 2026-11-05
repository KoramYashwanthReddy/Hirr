# HirrApp Enterprise Documentation Architecture

> **Master Entry Point & Engineering Documentation Registry**  
> **Platform Baseline**: HirrApp Enterprise Recruitment & Career Intelligence Platform  
> **Repository**: `careertrack-backend` | **Runtime**: Java 21 LTS (Spring Boot 3.x) & Modern Frontend

---

## 1. Documentation Directory Map

The HirrApp documentation repository is organized into nine canonical top-level areas, strictly decoupling interface contracts, business capabilities, system architecture, operational procedures, governance, and audit history.

```
docs/
├── README.md                      # [Single Source of Truth] Master documentation entry point
├── api/                           # API interface contracts, endpoints, schemas, versioning & errors
│   ├── README.md                  # API platform index and integration guide
│   ├── overview.md                # Base URLs, environments, content negotiation
│   ├── versioning.md              # Semantic versioning, deprecation headers, RFC 8594
│   ├── error-handling.md          # Problem details (RFC 7807), error envelopes, status codes
│   ├── security.md                # JWT authentication, RBAC, tenant isolation controls
│   └── [domain]/                  # Domain-specific API contracts (auth, jobs, apps, search, etc.)
├── architecture/                  # System-wide architecture, bounded contexts & data models
│   ├── system-overview.md         # Macro architecture, microservices map, component topology
│   ├── service-boundaries.md      # Bounded contexts, domain separation, dependency rules
│   ├── database-architecture.md   # Data isolation, PostgreSQL schema topology, migration governance
│   ├── microservices/             # Microservice domain specifications, outbox, kafka, gateway
│   ├── notifications/             # Multi-channel notification architecture & delivery policies
│   ├── calendar/                  # Calendar synchronization & availability architectures
│   └── interviews/                # Interview lifecycle, state machines & anti-collision specs
├── features/                      # Business feature specifications, workflows & entitlement models
│   ├── README.md                  # Feature catalog index & business capability overview
│   ├── catalog.md                 # Comprehensive catalog of candidate, recruiter & admin features
│   ├── matrix.md                  # Role entitlement matrix, subscription quotas & service dependencies
│   ├── search/                    # Unified Search Platform: ranking algorithms, trigram, faceting
│   ├── billing/                   # Subscription plans (Free/Starter/Pro/Enterprise), quotas, Stripe
│   ├── jobs/                      # Job lifecycle, moderation, verified employer authenticity
│   ├── applications/              # Application tracking pipeline, transparency & blind screening
│   ├── candidates/                # Career passport, profile dashboard, secure resume storage
│   ├── companies/                 # Company workspaces, verification workflows, team seats
│   ├── interviews/                # Interview scheduling, structured scorecards, double-booking guard
│   └── notifications/             # Multi-channel routing, alert delivery, preference matrices
├── operations/                    # Operational runbooks, cutover procedures & reliability guides
│   ├── capacity/                  # Autoscaling policies, Kubernetes resource sizing, HPA
│   ├── cutover/                   # Monolith deprecation, traffic cutover, rollback criteria
│   ├── disaster-recovery/         # Database backup, RPO/RTO objectives, failover runbooks
│   ├── observability/             # Prometheus alert catalogs, OpenTelemetry tracing, SLOs
│   └── runbooks/                  # Emergency response runbooks, deployment checklists
├── governance/                    # Enterprise security controls, compliance & data privacy
│   ├── security/                  # Internal service auth, zero-trust egress, secret management
│   ├── compliance/                # SOC 2 controls, GDPR data subject rights, audit logging
│   └── policies/                  # Tenancy rules, dependency management, coding standards
├── testing/                       # Test strategy, performance benchmarks & acceptance criteria
│   ├── performance/               # Benchmark results, load testing scenarios, latency percentiles
│   └── acceptance/                # Acceptance test suites, concurrency matrices, chaos verification
├── integrations/                  # External partner integrations & enterprise adapters
│   ├── ats/                       # ATS bidirectional connectors (Workday, Greenhouse, Lever)
│   ├── calendar/                  # Calendar providers (Google Calendar, Microsoft Outlook, CalDAV)
│   ├── communications/            # Email (SendGrid), SMS (Twilio), Web push gateways
│   └── ai-analytics/              # External career intelligence and salary benchmarking APIs
├── recruitment/                   # Phase 5 Recruitment System acceptance & readiness artifacts
│   └── module-[37-44]/            # Verified production readiness modules (retained for test compatibility)
└── archive/                       # Historical sprint audits, legacy roadmaps & superseded artifacts
    ├── architecture/              # Sprint-by-sprint architecture milestone audits (modules 01-37)
    ├── audits/                    # Historical jobs, recruitment, and repository quality audits
    ├── husp/                      # Unified Search Platform historical module audits (modules 01-85)
    └── recruitment/               # Historical recruitment milestone records & transition logs
```

---

## 2. Documentation Governance & Principles

### Proper Semantic File Naming & Zero Module Prefixes
* **Rule**: No file in `docs/` may use generic `module-XX-` prefixes (e.g., `module-46-architecture.md`, `MODULE_01_EXECUTIVE_SUMMARY.md`).
* **Semantic Naming**: Files must be named directly after their actual capability, technical domain, or responsibility (e.g., `architecture.md`, `executive-summary.md`, `commercial-rules.md`, `database-verification.md`).
* **Historical Traceability**: Historical sprint reviews, if partitioned by milestone or phase, reside in `docs/archive/` under descriptive milestone directories (`milestones-01-10/`, `phases-01-10/`).

### Strict Five-File Rule
* **Rule**: No individual directory within `docs/` may contain more than **five direct files**.
* **Subdirectory Accounting**: Subdirectories within a parent directory do not count toward that parent's direct file count.
* **Partitioning**: When a domain or category requires more than five documents, it must be partitioned into specialized, semantically named subdirectories (e.g., `details/`, `policies/`, `runbooks/`, `reports/`).

### Separation of Interface from Capability
* **Interface Contracts (`docs/api/`)**: Focus solely on HTTP endpoints, parameter schemas, JSON request/response structures, HTTP error codes, and transport-level authentication. No internal business logic or UI implementation narratives.
* **Feature Specifications (`docs/features/`)**: Focus on domain business logic, state machines, user personas, subscription quotas, compliance rules, and end-to-end user workflows.

### Zero Hardcoded Implementations
* Documented subscription limits, pricing figures, and feature quotas must mirror the authoritative configuration files (`application.yaml`) and database seeds (`V1__baseline_schema.sql`).
* No obsolete mock credentials or sample production endpoints may be committed to documentation.

---

## 3. Role-Based Navigation Paths

### For Software Engineers (New Developers)
1. Read the [System Overview](architecture/system-overview.md) and [Service Boundaries](architecture/service-boundaries.md) to understand modular architecture.
2. Inspect the [API Overview](api/overview.md) and [API Security Controls](api/security.md).
3. Review feature specifications under [Feature Catalog](features/catalog.md) before implementing changes.

### For API Integrators & Frontend Engineers
1. Consult the [API Specification Registry](api/README.md) and [Standard Error Envelopes](api/error-handling.md).
2. Review domain endpoints: [Job API](api/jobs/README.md), [Application API](api/applications/README.md), and [Authentication API](api/auth/README.md).
3. Review [API Versioning & Deprecation Rules](api/versioning.md) for non-breaking client transitions.

### For Site Reliability Engineers (SRE) & Operators
1. Consult operational runbooks under [Operations Overview](operations/README.md).
2. Review [Autoscaling & Capacity Management](operations/capacity/README.md) and [Kubernetes Deployment Runbooks](operations/runbooks/README.md).
3. Check [Disaster Recovery & Backup Procedures](operations/disaster-recovery/README.md) for failover policies.

### For Security Auditors & Compliance Officers
1. Inspect the [Governance & Security Standards](governance/README.md).
2. Verify [Tenant Isolation & RBAC Controls](api/security.md).
3. Review [GDPR Data Privacy & Audit Trail Specifications](governance/compliance/README.md).

---

## 4. Architectural Domain Cross-Reference

| Business Domain | Core Spring Boot Module | Primary API Endpoint | Architecture Specification | Business Feature Guide |
| :--- | :--- | :--- | :--- | :--- |
| **Authentication** | `com.hyrrapp.modules.auth` | `/api/v1/auth` | [Identity Architecture](architecture/microservices/identity/README.md) | [Security & Auth](governance/security/README.md) |
| **Jobs Catalog** | `com.hyrrapp.modules.jobs` | `/api/v1/jobs` | [Service Boundaries](architecture/service-boundaries.md) | [Jobs Authenticity](features/jobs/authenticity/README.md) |
| **Applications** | `com.hyrrapp.modules.application` | `/api/v1/applications` | [Applications Architecture](architecture/microservices/applications/README.md) | [Pipeline & Blind Screening](features/applications/fair-hiring/README.md) |
| **Interviews** | `com.hyrrapp.modules.interview` | `/api/v1/interviews` | [Interview State Machine](architecture/interviews/README.md) | [Scheduling Workflows](features/interviews/README.md) |
| **Profiles** | `com.hyrrapp.modules.profile` | `/api/v1/profiles` | [Profile Domain Architecture](features/profiles/README.md) | [Career Passport](features/candidates/career-passport/README.md) |
| **Company** | `com.hyrrapp.modules.company` | `/api/v1/companies` | [Company Workspace Spec](architecture/microservices/company/README.md) | [Company Verification](features/companies/verification/README.md) |
| **Billing** | `com.hyrrapp.modules.billing` | `/api/v1/billing` | [Subscription Architecture](features/billing/subscription/README.md) | [Plans & Quotas](features/matrix.md) |
| **Search** | `com.hyrrapp.modules.search` | `/api/v1/search` | [Search Platform Spec](features/search/README.md) | [Ranking & Filtering](features/search/README.md) |
| **Notifications** | `com.hyrrapp.modules.notification` | `/api/v1/notifications` | [Notification Architecture](architecture/notifications/README.md) | [Delivery Channels](features/notifications/README.md) |
