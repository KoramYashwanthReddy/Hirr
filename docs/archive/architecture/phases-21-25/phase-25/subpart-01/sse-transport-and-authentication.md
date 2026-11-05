# Module 25 — Server-Sent Events Transport and Authentication Architecture

## 1. Overview & Transport Contract

The Server-Sent Events (SSE) subsystem provides a durable, authenticated, low-overhead push pipeline from `services/hyrrapp-notification-service` to modern web browsers.

### API Endpoint Specification
- **URL**: `GET /api/v1/notifications/stream` (also available via `/api/notifications/stream`)
- **Protocol**: HTTP/1.1 or HTTP/2
- **MIME Type**: `text/event-stream`
- **Headers**:
  - `Cache-Control: no-cache`
  - `Connection: keep-alive`
  - `X-Accel-Buffering: no` (disables proxy buffering in NGINX)
- **Parameters**:
  - `ticket` (Query Param, optional if Bearer token header is supported): 32-byte URL-safe base64 string.
  - `Last-Event-ID` (HTTP Header, optional): ID of the last event processed by client.

---

## 2. Authentication & Stream Ticket Protocol

Browser `EventSource` instances do not support setting custom `Authorization` request headers. Passing long-lived JWTs in URLs is prohibited because:
1. URLs are logged in reverse proxy logs, server access logs, and load balancers.
2. URLs are saved in browser history and referer headers.
3. Tokens in URLs cannot be safely scoped or revoked without invalidating the user's primary login.

### Stream Ticket Exchange Flow

```mermaid
sequenceDiagram
    autonumber
    participant Browser as Browser Client (notifications.js)
    participant Auth as Notification Auth Layer
    participant TicketMgr as SseStreamTicketService
    participant Registry as SseConnectionRegistry

    Note over Browser,Auth: Step 1: Request Ephemeral Ticket
    Browser->>Auth: POST /api/v1/notifications/stream-ticket (Authorization: Bearer <jwt>)
    Auth->>Auth: Validate JWT & Extract NotificationPrincipal(userId, tenantId, role)
    Auth->>TicketMgr: generateTicket(principal)
    TicketMgr-->>Browser: HTTP 200 { ticket: "v7k9...a3", expiresInSeconds: 30 }

    Note over Browser,Registry: Step 2: Establish SSE Connection
    Browser->>Registry: GET /api/v1/notifications/stream?ticket=v7k9...a3
    Registry->>TicketMgr: consumeTicket("v7k9...a3")
    alt Valid & Unused Ticket
        TicketMgr-->>Registry: Returns StreamTicket(userId, tenantId)
        Registry->>Registry: Register SseConnection in ConcurrentHashMap
        Registry-->>Browser: HTTP 200 text/event-stream
        Registry->>Browser: event: connected\ndata: {"eventType":"connected"}\n\n
    else Missing, Expired, or Already Used
        TicketMgr-->>Registry: null
        Registry-->>Browser: HTTP 401 Unauthorized
    end
```

### Ticket Invariant Guarantees
- **Narrow Lifetime**: Defaults to 30 seconds (`hyrrapp.notification.sse.ticket-validity-seconds: 30`).
- **Single-Use**: Consumed immediately on connection establishment (`ticketStore.remove(ticketId)`).
- **Zero Credential Exposure**: Contains no passwords, JWT signatures, or symmetric keys.
- **Auto-Eviction**: Scheduled cleanup evicts abandoned, expired tickets every 60 seconds.

---

## 3. Connection Lifecycle & Resource Management

### 3.1 Connection Boundaries & Limits
- **Timeout**: 120,000 ms (2 minutes). When the timeout expires, the emitter completes cleanly and the browser reconnects with a fresh ticket.
- **Max Connections Per User**: 5 simultaneous streams (accommodating multiple tabs or devices). If a 6th stream is opened, the oldest connection is completed gracefully.
- **Max Global Connections**: 5,000 active streams. Prevents connection exhaustion during traffic surges.

### 3.2 Heartbeat Pings
To keep intermediate proxies and firewalls from dropping the long-lived connection:
- A scheduler fires every 15 seconds (`hyrrapp.notification.sse.heartbeat-interval-ms: 15000`):
```text
event: ping
id: ping-1761902400000
data: {"eventId":"...","eventType":"heartbeat","schemaVersion":1,"timestamp":"2026-10-31T09:20:00Z"}
```
- If a socket write fails with `IOException` or broken pipe, the connection is instantly removed from the registry and cleaned up.

---

## 4. Reconnection & Recovery Behavior

When network interruptions occur:
1. Native `EventSource` triggers the `onerror` event.
2. The client closes the broken `EventSource`.
3. The client applies an exponential backoff algorithm with jitter (2s, 4s, 8s, up to 30s max).
4. The client requests a new stream ticket via `POST /stream-ticket` and re-establishes the stream.
5. Upon successful reconnection, the client automatically executes `loadNotifications()` to reconcile any events missed during the disconnected interval.

---

## 5. Gateway & Proxy Compatibility

When deploying behind NGINX or Spring Cloud Gateway:
- **Buffering**: Ensure `proxy_buffering off;` and `proxy_read_timeout 3600s;`.
- **HTTP Version**: Prefer HTTP/2 to allow multiple SSE streams over a single TCP connection.
- **Chunked Transfer**: Spring MVC's `SseEmitter` automatically writes chunked responses conforming to RFC 8895.

