# HirrApp engineering documentation

This directory is the maintained engineering reference for the HirrApp backend and web client. It describes the repository as it exists today; proposed work is labeled as a recommendation and is not presented as shipped behavior.

## Start here

- [Repository and codebase audit](audits/codebase-audit.md): scope, measured inventory, findings, and prioritized engineering work.
- [Backend architecture](architecture/backend/README.md): core application, service boundaries, data, security, and runtime configuration.
- [UI architecture](architecture/ui/README.md): workspaces, frontend stacks, routing, API clients, and presentation security.
- [System context](architecture/system-context.md): major runtime relationships and trust boundaries.
- [Application UML reference](architecture/uml.md): actors, components, deployment profiles, domain classes, sequences, and state machines.
- [End-to-end application flow](architecture/application-flow.md): candidate, employer, recruiter, billing, and shared request lifecycles.
- [Integration flows](architecture/integration-flows.md): OAuth, webhooks, sync/import, outbound providers, and service-to-service calls.
- [API and security standards](standards/api-and-security.md): endpoint design, authorization, tenant boundaries, and secrets.
- [Local development](operations/local-development.md): setup, configuration, and common workflows.
- [Deployment and operations](operations/deployment.md): environments, health checks, migrations, and recovery expectations.
- [Quality practices](quality/quality-gates.md): build, tests, static checks, and release evidence.
- [Glossary](glossary.md): domain and architecture terms used throughout these docs.

## Feature documentation

Every feature has exactly six maintained files: an overview, end-to-end textual and visual flow, backend guide, UI guide, contracts/security/data guide, and improvement plan. Feature folders are named after capabilities and contain no phase, module, or milestone numbering.

| Feature | Overview | Flow |
|---|---|
| Analytics | [Overview](features/analytics/overview.md) | [Flow](features/analytics/flow.md) |
| Anomaly | [Overview](features/anomaly/overview.md) | [Flow](features/anomaly/flow.md) |
| Application | [Overview](features/application/overview.md) | [Flow](features/application/flow.md) |
| Auth | [Overview](features/auth/overview.md) | [Flow](features/auth/flow.md) |
| Automation | [Overview](features/automation/overview.md) | [Flow](features/automation/flow.md) |
| Billing | [Overview](features/billing/overview.md) | [Flow](features/billing/flow.md) |
| Cache | [Overview](features/cache/overview.md) | [Flow](features/cache/flow.md) |
| Calendar | [Overview](features/calendar/overview.md) | [Flow](features/calendar/flow.md) |
| Candidate | [Overview](features/candidate/overview.md) | [Flow](features/candidate/flow.md) |
| Communications | [Overview](features/communications/overview.md) | [Flow](features/communications/flow.md) |
| Company | [Overview](features/company/overview.md) | [Flow](features/company/flow.md) |
| Dashboard | [Overview](features/dashboard/overview.md) | [Flow](features/dashboard/flow.md) |
| Duplicate | [Overview](features/duplicate/overview.md) | [Flow](features/duplicate/flow.md) |
| Email | [Overview](features/email/overview.md) | [Flow](features/email/flow.md) |
| Evaluation | [Overview](features/evaluation/overview.md) | [Flow](features/evaluation/flow.md) |
| Event bus | [Overview](features/event-bus/overview.md)  | [Flow](features/event-bus/flow.md) |
| Feature flags | [Overview](features/feature-flags/overview.md)  | [Flow](features/feature-flags/flow.md) |
| Follow | [Overview](features/follow/overview.md) | [Flow](features/follow/flow.md) |
| Fraud governance | [Overview](features/fraud-governance/overview.md)  | [Flow](features/fraud-governance/flow.md) |
| Fraud queue | [Overview](features/fraud-queue/overview.md)  | [Flow](features/fraud-queue/flow.md) |
| Fraud ring | [Overview](features/fraud-ring/overview.md)  | [Flow](features/fraud-ring/flow.md) |
| Hiring manager | [Overview](features/hiring-manager/overview.md)  | [Flow](features/hiring-manager/flow.md) |
| Identity | [Overview](features/identity/overview.md) | [Flow](features/identity/flow.md) |
| Integration | [Overview](features/integration/overview.md) | [Flow](features/integration/flow.md) |
| Interview | [Overview](features/interview/overview.md) | [Flow](features/interview/flow.md) |
| Interviewer | [Overview](features/interviewer/overview.md) | [Flow](features/interviewer/flow.md) |
| Jobs | [Overview](features/jobs/overview.md) | [Flow](features/jobs/flow.md) |
| Messaging | [Overview](features/messaging/overview.md) | [Flow](features/messaging/flow.md) |
| Notification | [Overview](features/notification/overview.md) | [Flow](features/notification/flow.md) |
| Persistence | [Overview](features/persistence/overview.md) | [Flow](features/persistence/flow.md) |
| Preference | [Overview](features/preference/overview.md) | [Flow](features/preference/flow.md) |
| Recommendation | [Overview](features/recommendation/overview.md) | [Flow](features/recommendation/flow.md) |
| Recruiter | [Overview](features/recruiter/overview.md) | [Flow](features/recruiter/flow.md) |
| Recruitment | [Overview](features/recruitment/overview.md) | [Flow](features/recruitment/flow.md) |
| Referral | [Overview](features/referral/overview.md) | [Flow](features/referral/flow.md) |
| Resume intelligence | [Overview](features/resume-intelligence/overview.md)  | [Flow](features/resume-intelligence/flow.md) |
| Screening | [Overview](features/screening/overview.md) | [Flow](features/screening/flow.md) |
| Search | [Overview](features/search/overview.md) | [Flow](features/search/flow.md) |
| Superadmin | [Overview](features/superadmin/overview.md) | [Flow](features/superadmin/flow.md) |
| User | [Overview](features/user/overview.md) | [Flow](features/user/flow.md) |
| Velocity | [Overview](features/velocity/overview.md) | [Flow](features/velocity/flow.md) |
| Webhook | [Overview](features/webhook/overview.md) | [Flow](features/webhook/flow.md) |
| Websocket | [Overview](features/websocket/overview.md) | [Flow](features/websocket/flow.md) |

## Documentation rules

1. Link claims to source paths, configuration, migrations, or reproducible workflows.
2. Distinguish current behavior from recommendations and unverified assumptions.
3. Keep credentials, tokens, personal data, and production values out of examples.
4. Keep feature content in its six canonical files, including the dedicated textual and visual flow guide. Put cross-cutting design in `architecture/`, `standards/`, `operations/`, `quality/`, or `audits/`.
5. Update the feature improvement plan when an audit identifies a material gap; close items only with code and verification evidence.

