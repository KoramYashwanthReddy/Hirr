# Email and communication integrations

Module 15 extends the existing integration catalog, lifecycle, ownership checks, credential vault, adapter registry and activity log. It does not add calendar functionality.

## Operational providers

- `smtp-relay`: uses the encrypted `username` and `password` vault credentials plus non-secret `smtpHost`, `smtpPort`, `fromEmail`, and `useTls` configuration. A test message is submitted through SMTP and recorded as `ACCEPTED` only after the SMTP server accepts it.
- `slack`: uses either an encrypted `accessToken`/`botToken` or encrypted `webhookUrl` vault credential. Bot-token sends use `chat.postMessage`; incoming-webhook sends make a real POST to the configured Slack webhook.

The catalog is only operational when an adapter is registered at runtime. No provider is reported connected by the delivery endpoint unless its lifecycle status is `CONNECTED` and it is enabled.

## Delivery API

- `POST /api/v1/integrations/instances/{instanceId}/deliveries/test-email`
- `POST /api/v1/integrations/instances/{instanceId}/deliveries/test-message`
- `GET /api/v1/integrations/instances/{instanceId}/deliveries`
- `GET /api/v1/integrations/instances/{instanceId}/deliveries/{deliveryId}`

Submitting a test delivery requires the existing `TEST_CONNECTION` capability for the instance. Reading delivery records requires `VIEW_LOGS`; existing ownership checks enforce personal/company/platform boundaries. Results mask destinations in API responses and do not return credentials or message contents.

## Integration console

The existing Integration Details drawer exposes the test-delivery panel only for enabled, `CONNECTED` `smtp-relay` and `slack` instances. It validates the documented recipient/channel field locally, requires a confirmation, prevents duplicate submission while the request is active, and refreshes the last ten safe delivery records. The UI labels `ACCEPTED` as provider acceptance; it never claims recipient delivery or reading.

## Status and retries

`QUEUED` and `RETRY_SCHEDULED` records are claimed by the scheduled worker. `PROCESSING` is internal; `ACCEPTED` means the provider accepted the send, not that a recipient read or received it. Transient timeout, service-unavailable and rate-limit failures retry at most three times with exponential delay and small jitter; other failures become `FAILED`. A network timeout after provider acceptance can still produce a duplicate delivery on retry, so this is at-least-once processing, not exactly-once delivery.

Live credentials are intentionally not included in this repository; live SMTP and Slack verification must be performed in a controlled environment.
