# HirrApp API Architecture & Specification Registry

## 1. Overview
The HirrApp Enterprise Platform provides a comprehensive suite of RESTful and event-driven APIs powering candidate workflows, recruiter portals, enterprise ATS integrations, and administrative governance.

## 2. API Design Principles
* **Contract-First REST**: Standardized JSON envelopes, idempotent mutation operations, and semantic HTTP status codes.
* **Semantic Versioning**: All production endpoints adhere to `/api/v1/...` with explicit deprecation policies (`Sunset` and `Link` headers).
* **Tenant Isolation**: Mandatory company and candidate boundaries enforced via JWT claim resolution (`companyId`, `tenantId`).
* **Zero Hardcoded Contracts**: Schemas and validation limits mirror production Spring Boot DTOs and database constraints.

## 3. API Domain Inventory
* [Authentication & Identity](auth/README.md) - OAuth2, JWT issuance, MFA, and session lifecycle.
* [Job Catalog & Authenticity](jobs/README.md) - Job posting, draft workflows, search indexes, and trust verification.
* [Application Lifecycle](applications/README.md) - Candidate application submissions, status tracking, and blind screening.
* [Candidate Profiles](candidates/README.md) - Profile management, career passports, and resume parsing.
* [Company & Verification](companies/README.md) - Company workspaces, team invitations, and enterprise verification.
* [Interview Scheduling](interviews/README.md) - Interview lifecycle, calendar sync, and double-booking guardrails.
* [Billing & Entitlements](billing/README.md) - Subscription plans, usage quotas, and Stripe webhooks.
* [Notifications & Alerts](notifications/README.md) - Multi-channel alerts, delivery receipts, and preference management.
* [Search Platform](search/README.md) - Unified candidate and job search, faceting, and relevance ranking.
* [System Governance](governance/README.md) - Versioning, deprecation rules, and compatibility policies.
* [Administrative API](admin/README.md) - Superadmin audit logs, taxonomy management, and moderation controls.
