# Distributed Reliability Audit

## Current state

The repository is one application process with PostgreSQL and Redis dependencies. It contains an in-process async `EnterpriseEventBus`, persisted automation outbox/inbox, webhook delivery/recovery, and a persisted saga coordinator with a company-onboarding saga and scheduled lease recovery. No independent broker transport/consumer or separately deployed saga participant was verified; these are in-process/shared-database mechanisms today.

## Evidence and verification

- Source anchors: `modules/automation/entity/OutboxEvent.java`, `ConsumerInboxEntity.java`, `modules/jobs/service/BackgroundJobOrchestrationEngine.java`, `modules/webhook/delivery/`, `modules/webhook/recovery/`.
- Additional source anchors: `common/event/EnterpriseEventBus.java`, `common/saga/DefaultSagaCoordinator.java`, `common/saga/workflow/CompanyOnboardingSagaDefinition.java`, and `src/main/resources/db/manual/V64_1__saga_orchestration_foundation.sql`.
- Focused tests exist in `EventBusAndMessagingPlatformTest`, `TransactionalOutboxAndInboxReliabilityTest`, and `DistributedSagaOrchestrationTest`; these exercise local mechanisms, not a broker-connected multi-process deployment.
- Full Maven suite passed 4,631 tests with 0 failures/errors and 3 skipped under H2 with Redis disabled. Passing local tests do not establish distributed delivery guarantees; no broker is configured.
- No real email, payment, calendar, webhook, or customer notification was sent. No broker outage, duplicate delivery, replay, concurrency, or recovery drill was run.

## Gaps before distributed operation

Verify atomic outbox writes, stable event IDs and schema versions, consumer inbox uniqueness, idempotency scope, bounded retry/backoff, dead-letter inspection/replay, ordering assumptions, poison-message handling, reconciliation and observability. Add failure-injection and multi-process tests only after infrastructure and non-production test isolation are available. Keep direct module calls/local transactions while the application remains one deployable unit. The [40-module verification matrix](platform-verification-matrix.md) distinguishes existing outbox/inbox code from broker-backed delivery verification.
