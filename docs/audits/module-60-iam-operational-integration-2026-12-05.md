# Module 60 IAM operational integration review (in progress)

Date: 2026-12-05. Scope: checked-out core WebSocket authentication path and adjacent notification, messaging, API key, webhook, and automation source. This is not a Module 60 or Phase 12 completion certificate.

## Implemented in this pass

`WebSocketAuthInterceptor` now requires an active persisted `UserPrincipal` for every STOMP subscription. It also rejects client `SEND` frames addressed directly to broker destinations; client publishing must use `/app/`. Existing `/topic/chat.*`, `/topic/support.queue.chats`, `/topic/company.*`, `/topic/tenant.*`, and `/user/queue/realtime` destination conventions remain available through their existing authorization paths. Focused tests cover anonymous and inactive realtime subscribers and direct broker publication attempts.

Company API key metadata lookup now checks membership against the key's own company, allowing an authorized member of a secondary company to read its key. Company key update, rotation, and revocation additionally require the existing `MANAGE_CREDENTIALS` capability; basic company scope access alone no longer authorizes credential mutations.

## Source inventory and boundaries

- The core application contains `notification` services and preferences, `messaging` reliability services, `websocket` STOMP configuration and realtime publisher, `integration/apikey` management, `webhook` delivery and recovery, and `automation` workflow/outbox services. File presence does not establish end-to-end operation.
- `RealtimePublisher` addresses users by email; `DomainEventRealtimeListener` resolves event user IDs through `UserRepository`. The session registry is in memory and explicitly single-instance. Delivery after reconnect, multi-node presence, and event deduplication across devices remain unverified.
- Existing role-specific React pages include system-admin notifications, integrations, and automations. Their complete API, authorization, and browser workflow coverage has not been verified in this pass.
- No schema change or migration was added in this pass.

## Verification in this pass

`.\mvnw.cmd test '-Dtest=WebSocketAuthInterceptorTest,SupportChatWebSocketAuthorizationTest' '-Dlogging.level.root=ERROR'` passed: 9 tests, 0 failures, 0 errors, 0 skipped. The first sandboxed attempt could not create `C:\.m2\repository`; the rerun with Maven repository access passed. `git diff --check` on the changed Java files passed. PostgreSQL, service reactor, frontend, and browser end-to-end tests were not run for this change.

The final combined command `.\mvnw.cmd test '-Dtest=PlatformApiKeyServiceTest,SupportChatWebSocketAuthorizationTest,WebSocketAuthInterceptorTest' '-Dlogging.level.root=ERROR'` passed: 18 tests, 0 failures, 0 errors, 0 skipped. An earlier combined run failed one missing-principal test because the production source was edited during Maven compilation; a settled-source recompile and rerun passed. This focused suite does not establish database, HTTP security, or browser behavior.

## Open integration work

Canonical IAM recipient and organization resolution, messaging participant lifecycle, full API key lifecycle and machine identity integration, webhook owner and event scope, workflow ownership, reusable future-feature contracts, and role-specific UI journeys still need implementation review and functional evidence. Notification delivery, retries, PostgreSQL concurrency, cross-service event delivery, frontend behavior, and end-to-end recovery have not been established by this review.

Module 60 status: **in progress**. Phase 12 status: **not verified complete**. Production activation: **NO-GO pending functional coverage and isolated integration testing**.
