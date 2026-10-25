# HirrApp Enterprise Architecture & Technical Documentation

Welcome to the central technical documentation repository for **HirrApp — Smart Recruitment, Candidate Profiles & Enterprise Microservices Platform**.

All architecture specifications, service blueprints, API contracts, deployment runbooks, and implementation guides are organized by functional domain under this directory.

---

## Master Architecture & Engineering Index

```
docs/
├── architecture/          # High-Level Architecture & Persistence Strategy
│   ├── system-overview.md       # Microservices & modular core topology, bounded contexts, port allocations
│   ├── database-architecture.md # Single-writer ownership, schema migrations, transactional outbox/inbox
│   └── service-boundaries.md    # Service boundary matrix, decoupling roadmap, and communication protocols
├── api/                   # REST Contracts, Gateway Routing & Events
│   ├── api-standards.md         # Unified REST conventions, ApiResponse<T> envelope, error codes, pagination
│   ├── gateway-routing.md       # Edge Gateway reverse-proxy, dynamic dispatching, header sanitization
│   └── event-contracts.md       # Domain event catalog, outbox schemas, idempotency keys
├── security/              # Enterprise Security & Inter-Service Trust
│   ├── security-architecture.md # Zero-Trust IAM, stateless filters, role-based authorization
│   ├── internal-service-auth.md # Cryptographic time-bound HMAC-SHA256 signing, 5-minute replay window
│   └── tenant-isolation.md      # Multi-tenancy isolation boundaries, webhook cryptographic verification
├── services/              # Autonomous Microservices Guides
│   ├── api-gateway.md           # Port 8080: GatewayDispatcherController, forwarder, hop-by-hop stripping
│   ├── core-backend.md          # Port 8081: Core monolithic recruitment platform, jobs, candidates, IAM
│   ├── notification-service.md  # Port 8082: Async notification delivery, email templates, tenant audit
│   └── billing-service.md       # Port 8083: Commercial tiers (Free ₹1, Premium ₹5, Pro ₹15), webhooks
├── operations/            # Local Development & Production Runbooks
│   ├── local-development.md     # JDK 21 LTS, Maven wrapper, concurrent multi-service startup, health checks
│   ├── docker-compose.md        # Microservices compose environment, PostgreSQL, Redis, health probes
│   └── ci-cd-pipeline.md        # Canonical GitHub Actions workflow, isolated PostgreSQL 16 verification
└── testing/               # Testing Strategy & Quality Assurance
    └── testing-strategy.md      # Testing pyramid, services reactor tests (25/25), core baseline (3/3), PostgreSQL concurrency
```

---

## Domain Subsystems Index

| Domain Subsystem | Directory | Scope & Description | Key Capabilities |
|:---|:---|:---|:---|
| **Core Architecture** | [`architecture/`](architecture/) | System overview, modular monolith kernel, autonomous microservices, and database persistence. | Hybrid Strangler Fig, DDD bounded contexts, PostgreSQL isolation. |
| **API & Gateway** | [`api/`](api/) | Ingress gateway routing, REST standards, error envelopes, and event contracts. | Dynamic reverse proxy, header sanitization, `/api/v1/` routes. |
| **Security & Trust** | [`security/`](security/) | Defense-in-depth security, HMAC request signing, webhook authenticity, and tenant isolation. | HMAC-SHA256 inter-service signatures, replay protection window. |
| **Microservices** | [`services/`](services/) | Service-specific architectural and deployment guides. | Edge Gateway (8080), Core (8081), Notifications (8082), Billing (8083). |
| **Operations** | [`operations/`](operations/) | Local developer environment setup, Docker Compose, and CI/CD pipelines. | Multi-service local execution, health checks, GitHub Actions CI. |
| **Testing** | [`testing/`](testing/) | Test execution strategies, microservices reactor, and database concurrency suites. | Reactor test suite (25/25), baseline (3/3), PostgreSQL (43 tests). |
| **Profiles Platform** | [`profiles/`](profiles/) | Canonical personal profile, professional portfolio, candidate dashboard, and resume storage. | Experience, education, portfolio, resume parser, GDPR consent. |
| **Subscription & Billing** | [`subscription/`](subscription/) | Commercial billing, plans, quotas, add-ons, payments, Razorpay gateway integration. | Free ₹1, Premium ₹5, Pro ₹15 commercial invariants, payment deduplication. |
| **Recommendation Engine** | [`recommendation-engine/`](recommendation-engine/) | Candidate-job semantic matching, vector scoring, graph traversal, and caching. | Ranking telemetry, Grafana observability dashboards, inference pipelines. |
| **Calendar & Scheduling** | [`calendar/`](calendar/) | Event scheduling, recurrence rules, Google/Outlook sync, conflict reconciliation. | Calendar runbooks, interview scheduling, availability slots. |
| **Integrations & Webhooks** | [`integrations/`](integrations/) | Webhook delivery engine, retry/dead-letter queues, event bus triggers, external ATS sync. | Inbound webhook verification, outbound retry backoff. |
| **Enterprise ATS Connectors** | [`ats-integrations/`](ats-integrations/) | Enterprise ATS integrations (Greenhouse, Lever, Workday), HMAC webhooks, and company owner console. | Multi-provider ATS synchronization, inbound replay defense. |
