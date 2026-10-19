# Webhook Event Delivery Engine

Module 20 delivers these verified HirrApp domain events supported by Module 19: `USER_REGISTERED`, `PASSWORD_RESET_REQUESTED`, `APPLICATION_CREATED`, `APPLICATION_SUBMITTED`, `APPLICATION_STATUS_CHANGED`, `STAGE_CHANGED`, `INTERVIEW_CREATED`, `INTERVIEW_RESCHEDULED`, `INTERVIEW_CANCELLED`, `INTERVIEW_COMPLETED`, and `INTERVIEW_NO_SHOW`. Delivery rows are created in the same transaction as the existing outbox event, scoped to the event owner, and deduplicated by `(event_id, endpoint_id)`.

## Contract

Each request is a UTF-8 JSON envelope with `id`, `delivery_id`, `type`, `schema_version`, `created_at`, and an explicit allowlisted `data` object. Payloads over 256 KiB are rejected before dispatch. The exact serialized bytes are signed with HMAC-SHA256 using the endpoint secret:

`X-Hyrr-Signature: v1=<lowercase hex HMAC-SHA256(secret, exact request body bytes)>`

The delivery also includes `X-Hyrr-Event-Id`, `X-Hyrr-Delivery-Id`, and `X-Hyrr-Event-Type`. Secrets are decrypted only at dispatch and are never returned by delivery APIs.

## Lifecycle and retry policy

Rows transition through `PENDING`, `DELIVERING`, `RETRY_SCHEDULED`, `SUCCEEDED`, `FAILED`, or `CANCELLED`. Claims use a short pessimistic-lock transaction with `SKIP LOCKED`; the HTTP request runs after that transaction has committed, and completion verifies the claim token so stale workers cannot overwrite a newer claim.

2xx is success. 408, 429, 5xx, and connection/timeout/DNS failures retry with bounded exponential backoff and jitter, up to five attempts. A numeric `Retry-After` value is honored and capped at one hour; malformed values fall back to exponential backoff. 3xx (redirects are disabled), other 4xx, payload errors, secret errors, response-size violations, and changed/inactive endpoint configuration are permanent outcomes. Response bodies are capped at 64 KiB and are not retained.

## Security and limitation

The same Module 19 destination validator runs when an endpoint is configured and immediately before every connection. Requests require HTTPS by default, disallow redirects and credentials, and reject private, loopback, link-local, metadata, and reserved destinations. Because the JDK HTTP client resolves DNS again during connection establishment, validation is a preflight guard rather than an IP-pinned connection; DNS rebinding between validation and connect remains a documented residual limitation.

Owner-scoped history is available at `GET /api/webhooks/{endpointId}/deliveries` and `GET /api/webhooks/{endpointId}/deliveries/{deliveryId}`. No manual redelivery or full dead-letter workflow is included in this module.

Event registration is fail-closed: supported-event delivery persistence failures propagate and roll back the domain-event transaction; they are not logged as successful registration. Duplicate publication is skipped after the `(event_id, endpoint_id)` existence check, with the database unique constraint as the final concurrent guard. This provides durable at-least-once scheduling, not exactly-once external delivery. If a remote server accepts a request and the sender times out or crashes before completion, a retry may produce a duplicate; consumers must use `delivery_id` or `id` for idempotency.

Verification status: focused webhook tests cover event matching, ownership, inactive/unsubscribed/unsupported filtering, duplicate suppression, persistence-failure propagation, payload filtering, and exact-byte HMAC output. `WebhookDeliveryPostgresIntegrationTest` is an opt-in PostgreSQL test using `WEBHOOK_PG_TEST_URL`, `WEBHOOK_PG_TEST_USER`, and `WEBHOOK_PG_TEST_PASSWORD`; it verifies two concurrent `SKIP LOCKED` claims select different rows and is skipped when those variables are absent. It does not replace full repository-level integration coverage for lease expiry, stale completion, retry exhaustion, and rollback. Full startup readiness still requires the intended environment; local startup was blocked by the sandbox-owned temporary-directory restriction, not by a reported application bean failure.

Modules 21 and 22, the message bus, and Calendar behavior are intentionally outside this change.
