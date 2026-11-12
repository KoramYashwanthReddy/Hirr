# Codebase audit index

This folder is the canonical audit workspace. There is one detailed audit file per core feature/module, one per service-reactor project, and one per frontend workspace or shared browser surface. Each module file separates current source/UI/test evidence from the target improved flow. `UNVERIFIED` means the repository alone does not prove runtime behavior.

## Audit map

- [Cross-cutting platform readiness](platform-readiness.md)
- [Competitor-informed product benchmark](market-benchmark.md)

## Core platform packages

- [Application bootstrap](platform/application-bootstrap.md)
- [Shared core components](platform/common.md)
- [Core configuration and security](platform/config.md)
- [Core gateway package](platform/gateway.md)

## Core features and modules

- [analytics](features/analytics.md)
- [anomaly](features/anomaly.md)
- [application](features/application.md)
- [auth](features/auth.md)
- [automation](features/automation.md)
- [billing](features/billing.md)
- [cache](features/cache.md)
- [calendar](features/calendar.md)
- [candidate](features/candidate.md)
- [communications](features/communications.md)
- [company](features/company.md)
- [dashboard](features/dashboard.md)
- [duplicate](features/duplicate.md)
- [email](features/email.md)
- [evaluation](features/evaluation.md)
- [event-bus](features/event-bus.md)
- [feature-flags](features/feature-flags.md)
- [follow](features/follow.md)
- [fraud-governance](features/fraud-governance.md)
- [fraud-queue](features/fraud-queue.md)
- [fraud-ring](features/fraud-ring.md)
- [hiring-manager](features/hiring-manager.md)
- [identity](features/identity.md)
- [integration](features/integration.md)
- [interview](features/interview.md)
- [interviewer](features/interviewer.md)
- [jobs](features/jobs.md)
- [messaging](features/messaging.md)
- [notification](features/notification.md)
- [persistence](features/persistence.md)
- [preference](features/preference.md)
- [recommendation](features/recommendation.md)
- [recruiter](features/recruiter.md)
- [recruitment](features/recruitment.md)
- [referral](features/referral.md)
- [resume-intelligence](features/resume-intelligence.md)
- [screening](features/screening.md)
- [search](features/search.md)
- [superadmin](features/superadmin.md)
- [user](features/user.md)
- [velocity](features/velocity.md)
- [webhook](features/webhook.md)
- [websocket](features/websocket.md)

## Maven service-reactor projects

- [hyrrapp-applications-service](services/hyrrapp-applications-service.md)
- [hyrrapp-billing-service](services/hyrrapp-billing-service.md)
- [hyrrapp-common](services/hyrrapp-common.md)
- [hyrrapp-company-service](services/hyrrapp-company-service.md)
- [hyrrapp-gateway](services/hyrrapp-gateway.md)
- [hyrrapp-governance-service](services/hyrrapp-governance-service.md)
- [hyrrapp-identity-service](services/hyrrapp-identity-service.md)
- [hyrrapp-interview-service](services/hyrrapp-interview-service.md)
- [hyrrapp-jobs-service](services/hyrrapp-jobs-service.md)
- [hyrrapp-messaging-service](services/hyrrapp-messaging-service.md)
- [hyrrapp-notification-service](services/hyrrapp-notification-service.md)
- [hyrrapp-profile-service](services/hyrrapp-profile-service.md)
- [hyrrapp-recommendation-service](services/hyrrapp-recommendation-service.md)
- [hyrrapp-search-service](services/hyrrapp-search-service.md)
- [hyrrapp-social-service](services/hyrrapp-social-service.md)

## Frontend workspaces and surfaces

- [admin](ui/admin.md)
- [auth-pages](ui/auth-pages.md)
- [common](ui/common.md)
- [company-admin](ui/company-admin.md)
- [company-owner](ui/company-owner.md)
- [hiring-manager](ui/hiring-manager.md)
- [individual-poster](ui/individual-poster.md)
- [integrations](ui/integrations.md)
- [interviewer](ui/interviewer.md)
- [onboarding](ui/onboarding.md)
- [react-app](ui/react-app.md)
- [recruiter](ui/recruiter.md)
- [shared-browser-platform](ui/shared-browser-platform.md)
- [static-host-and-routing](ui/static-host-and-routing.md)
- [superadmin](ui/superadmin.md)
- [user](ui/user.md)

## Conditional new capabilities

- [customer-support](proposed/customer-support.md)
- [data-portability](proposed/data-portability.md)
- [localization-regionalization](proposed/localization-regionalization.md)
- [offer-workflow](proposed/offer-workflow.md)
- [privacy-operations](proposed/privacy-operations.md)
- [talent-crm](proposed/talent-crm.md)
- [tenant-administration](proposed/tenant-administration.md)
- [trust-safety-cases](proposed/trust-safety-cases.md)

## How to use this audit

1. Start from the desired persona journey and follow its feature, service and UI audit files.
2. Treat source/test counts as inventory signals. They do not mean tests passed or behavior is production-ready.
3. Resolve `UNKNOWN`/`UNVERIFIED` by tracing source, running the relevant test/build, and checking the selected staging deployment. Record evidence and commit.
4. Close findings only when acceptance criteria, security/tenant cases, failure/recovery, observability and UI accessibility have evidence.
5. Keep module-specific work in the owning audit file. Keep shared risks in `platform-readiness.md` to avoid duplicated backlogs.
