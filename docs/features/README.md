# HirrApp Enterprise Feature Architecture & Domain Catalog

## 1. Executive Summary
HirrApp is a next-generation recruitment and career intelligence platform. The system decouples business capabilities into cohesive domains, backed by Spring Boot services, PostgreSQL transactional stores, Redis distributed caches, and a reactive frontend.

## 2. Feature Domain Inventory
| Feature Domain | Primary Capabilities | Technical Stack | Architectural Documentation |
| :--- | :--- | :--- | :--- |
| **Search Platform** | Multi-faceted candidate and job search, keyword weighting, geo-distance filters | PostgreSQL tsvector, Trigram indices, Redis cache | [Search Documentation](search/README.md) |
| **Billing & Subscriptions** | Tiered subscription plans (Free, Starter, Professional, Enterprise), quota enforcement | Stripe webhook processing, Redis quota counters | [Billing Documentation](billing/README.md) |
| **Job Authenticity & Catalog** | Verified employer trust badges, spam mitigation, job lifecycle transitions | Async moderation queue, audit logging | [Jobs Documentation](jobs/README.md) |
| **Application Lifecycle** | Kanban stage transitions, blind resume screening, response time tracking | Distributed state machine, optimistic locking | [Applications Documentation](applications/README.md) |
| **Candidate Experience** | Reusable career passport, profile completeness scoring, resume parsing | Secure document storage, asynchronous parsing | [Candidates Documentation](candidates/README.md) |
| **Company Workspaces** | Multi-tenant organization boundaries, role hierarchies, corporate verification | Tenant context propagation, Spring Security RBAC | [Companies Documentation](companies/README.md) |
| **Interview Scheduling** | Calendar two-way synchronization, double-booking prevention, candidate self-scheduling | Distributed locks, iCal/Google/Outlook adapters | [Interviews Documentation](interviews/README.md) |
| **Multi-Channel Notifications** | Email, SMS, web push, in-app notification inbox, rate limiting | Outbox pattern, idempotent email delivery | [Notifications Documentation](notifications/README.md) |
| **Career Intelligence** | Market salary benchmarking, AI candidate match scoring, skill gap analysis | Analytic pipelines, machine learning inference | [Career Intelligence](career-intelligence/README.md) |

## 3. Governance & Quality Guardrails
* **No Hardcoded Quotas**: Quotas and billing limits are sourced from authoritative configuration services.
* **Five-File Rule**: Each feature directory contains at most five direct files, organizing complex sub-capabilities into specialized subfolders.
* **Separation of Concerns**: HTTP contracts reside in `docs/api/`; business rules and operational workflows reside in `docs/features/`.
