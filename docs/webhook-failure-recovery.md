# Webhook failure recovery (Module 21)

Module 21 extends the Module 20 delivery state machine; it does not dispatch webhooks through a second engine.

## Failure states

`PENDING` and `RETRY_SCHEDULED` are worker-eligible states. `DELIVERING` is protected by a claim token and lease. Successful deliveries become `SUCCEEDED`; endpoint inactivity or a configuration-version mismatch becomes `CANCELLED`. Permanent HTTP responses (for example 4xx responses other than 408/429) are not retried. Retryable network errors and HTTP 408, 429, and 5xx responses use the existing bounded backoff and `max_attempts` policy.

When a retryable failure reaches `max_attempts`, the delivery becomes `DEAD_LETTERED` and one `webhook_dead_letters` row is created using the original `delivery_id`. The unique delivery reference prevents duplicate dead-letter records. If its endpoint no longer has an owner, the delivery stays `FAILED` with `RECOVERY_OWNER_UNAVAILABLE`; it is not marked dead-lettered without a durable owner-scoped record. Failure messages are bounded and redacted; payloads, secrets, and signatures are not copied into recovery records.

## Replay and ownership

Only the authenticated owner of the endpoint can view recovery data or request replay. The server derives ownership through `webhook_configs.owner_user_id`; request bodies contain no owner or tenant authority. Replay requires a dead-lettered delivery, an active endpoint whose configuration version still matches the delivery, and an available replay allowance. A pessimistic row lock prevents concurrent replay requests. Replay resets the same delivery to `PENDING`, preserving its identity, and normal Module 20 signing, endpoint validation, request limits, and dispatch are then used. Manual replays are capped at three per dead-letter record by default (`hyrrapp.webhooks.recovery.max-manual-replays`). Recovery responses include a bounded eligibility reason for unavailable replays.

Replay is queued, not an exactly-once guarantee. External side effects remain at-least-once. Automatic dead-lettering, replay acceptance, and replay rejection are recorded in `webhook_recovery_audits`, which is also owner-scoped.

## APIs

- `GET /api/webhooks/{endpointId}/recovery/failed`
- `GET /api/webhooks/{endpointId}/recovery/dead-letters`
- `GET /api/webhooks/{endpointId}/recovery/{deliveryId}`
- `POST /api/webhooks/{endpointId}/recovery/{deliveryId}/replay`
- `GET /api/webhooks/{endpointId}/recovery/history`

All list endpoints use bounded `page` and `size` values. Unauthorized and cross-owner access resolves through the existing endpoint ownership lookup.

## Database and verification

`schema.sql` is loaded at every startup (`spring.sql.init.mode=always`) and is the repository's schema source of truth; the new delivery columns use idempotent `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` statements so already initialized databases receive them. The dead-letter and audit tables and indexes use idempotent `CREATE ... IF NOT EXISTS` statements.

The Maven wrapper fails on this Windows installation because Java reports `user.home` as `C:\`, while the populated artifact cache is under `C:\Users\koram\.m2`. Compilation and focused webhook tests were run with cached Maven 3.9.11 and process-scoped `MAVEN_OPTS=-Duser.home=C:\Users\koram`. PostgreSQL tests are opt-in; set `WEBHOOK_PG_TEST_URL`, `WEBHOOK_PG_TEST_USER`, and `WEBHOOK_PG_TEST_PASSWORD`, then run `mvn -Dtest=WebhookRecoveryPostgresIntegrationTest,WebhookDeliveryPostgresIntegrationTest test`. The recovery integration test exercises PostgreSQL row-lock serialization, transactional rollback, and unique delivery constraints using isolated fixture tables; it does not boot the Spring service against PostgreSQL. Both PostgreSQL tests were skipped because those variables were not configured. The schema was inspected but not applied to a live database here.
