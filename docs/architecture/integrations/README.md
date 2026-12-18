# Integrations and Event Paths

## Integration & outbound security evidence (verified 2026-12-19)

The core backend includes packages under `com.hyrrapp.modules` for `integration`, `webhook`, `websocket`, `email`, `calendar`, `notification`, `messaging`, `eventbus`, and `billing`, with configuration in `application.yaml` for SMTP, OAuth2/OIDC, Redis, webhooks, and storage.

- **SSRF & outbound hardening:** `OutboundNetworkSecurityService` (`modules/integration/resilience/`), `WebhookDestinationValidator` (`modules/webhook/security/`), `WebhookClientConfig` (`Redirect.NEVER`), and `deploy/egress/` (Envoy / Smokescreen / NetworkPolicy).
- **Webhook signing & recovery:** `WebhookSignature` (`v1=<hex>` HMAC-SHA256) and `modules/webhook/recovery/` (`WebhookDeadLetter`, `WebhookRecoveryService`).
- **Event & background processing:** `HyrrAppApplication` enables `@EnableScheduling` and `@EnableAsync`; transactional outbox/inbox/dead-letter primitives exist in `com.hyrrapp.common.processing`. In the microservices profile (`docker-compose.microservices.yml`), Kafka and OpenSearch are configured.

```mermaid
flowchart LR
  Request[Application operation] --> DB[(PostgreSQL)]
  Request --> Outbox[Outbox / Event / Delivery Queue]
  Outbox --> Worker[Async Worker / Scheduled Job]
  Worker --> Guard[OutboundNetworkSecurityService / WebhookDestinationValidator]
  Guard --> Provider[External Provider / Webhook Endpoint]
  Provider -->|Success or Retry| DB
```

See [SSRF & Egress Hardening](../../security/ssrf-and-egress-hardening.md) for verified security controls and test evidence.
