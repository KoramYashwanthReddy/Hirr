# Integrations and event paths

## Integration evidence

The repository includes backend packages for `integration`, `webhook`, `websocket`, `email`, `calendar`, `notification`, `messaging`, `eventbus`, and `billing`; related configuration exists for SMTP, OAuth, calendar, payments, webhooks, Redis and object storage. The root POM includes mail, WebSocket, Redis and security dependencies. Provider credentials and live connectivity were not read or tested.

## Event and background processing

The entry point enables asynchronous execution and scheduling. Event bus, messaging, automation, webhook and outbox/inbox code is present. The actual broker, delivery guarantees, retry/dead-letter behavior, idempotency coverage, and cross-service event topology require runtime configuration and focused tests.

```mermaid
flowchart LR
  Request[Application operation] --> DB[(PostgreSQL)]
  Request --> Event[Event/outbox code where used]
  Event --> Consumer[Async consumer or scheduled job]
  Consumer --> Provider[External provider adapter]
  Provider --> Result[Delivery result / retry path]
  Result -. exact per integration is unverified .-> DB
```

This is a catalog-level model, not a claim that every operation uses an outbox.
