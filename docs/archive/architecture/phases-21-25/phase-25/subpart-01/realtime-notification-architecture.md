# Module 25 — Real-Time Notification Service Architecture

## 1. Architectural Purpose & Scope

Module 25 introduces a real-time, event-driven in-app notification subsystem into HirrApp (`services/hyrrapp-notification-service`). It establishes:
1. **Server-Sent Events (SSE) as Canonical Transport**: Lightweight, one-way HTTP/2 streaming from server to browser, replacing polling while maintaining compatibility with API Gateways and reverse proxies.
2. **Ephemeral Stream Ticket Authentication**: Secure, single-use, 30-second ticket exchange preventing long-lived JWT or access token exposure in SSE URLs.
3. **Cross-Device State Synchronization**: Instantaneous propagation of `notification.read`, `notification.unread`, and `notification.unread-count.changed` events across all active user sessions (desktop, mobile, multiple browser tabs).
4. **Browser Push Notification Lifecycle**: Push subscription management using standard browser Push API, backed by VAPID key exchange, suppression check (Module 22), consent check (Module 15), and quiet hours (Module 23).
5. **Durable Inbox Authority Invariant**: The PostgreSQL notification inbox remains the sole authoritative source of truth. Real-time events serve purely as invalidation and synchronization signals; no notification relies solely on ephemeral transport.
6. **Graceful Degradation & Fallback**: Automatic exponential backoff reconnection and REST polling fallback when SSE streaming is interrupted.

---

## 2. End-to-End System Architecture

```mermaid
flowchart TD
    subgraph ClientBrowser["Client Browser Tier (HTML/Vanilla JS)"]
        TabA["Device / Tab A\n(notifications.js)"]
        TabB["Device / Tab B\n(notifications.js)"]
        ServiceWorker["Service Worker\n(sw.js Push Handler)"]
    end

    subgraph ApiGateway["API Gateway & Reverse Proxy"]
        Gateway["hyrrapp-gateway\n(Streaming Timeout & Route Handler)"]
    end

    subgraph NotificationService["Notification Service (Port 8082)"]
        TicketService["SseStreamTicketService\n(Single-Use 30s Tickets)"]
        SseRegistry["SseConnectionRegistry\n(Connection Pool, Heartbeats, Eviction)"]
        RealtimeDispatcher["RealtimeNotificationService\n(Event Broadcaster & Syncer)"]
        PushService["BrowserPushNotificationService\n(VAPID, Suppression & Policy Check)"]
        InboxService["NotificationServiceImpl\n(Authoritative Persistence Core)"]
    end

    subgraph PolicyEngine["Pre-Dispatch Verification Tier"]
        Suppression["EmailSuppressionAndRecoveryService\n(Module 22)"]
        Consent["NotificationConsentPolicyEvaluator\n(Module 15)"]
        QuietHours["QuietHoursEvaluationService\n(Module 23)"]
    end

    subgraph Persistence["Authoritative Persistence Tier (PostgreSQL)"]
        NotifTable[("notifications")]
        PushSubTable[("notification_push_subscriptions")]
        PrefTable[("notification_preferences")]
    end

    TabA -->|1. POST /api/v1/notifications/stream-ticket| TicketService
    TicketService -->|2. Returns 30s ticket| TabA
    TabA -->|3. GET /api/v1/notifications/stream?ticket=...| SseRegistry
    TabB -->|Connects via stream ticket| SseRegistry

    InboxService -->|4. Persists Notification| NotifTable
    InboxService -->|5. Triggers Realtime Dispatch| RealtimeDispatcher
    RealtimeDispatcher -->|6. Emits Minimal Invalidation Event| SseRegistry
    SseRegistry -->|7. SSE Stream Event| TabA
    SseRegistry -->|7. SSE Stream Event| TabB
    
    TabA -->|8. User marks read: PATCH /read| InboxService
    InboxService -->|9. Emits notification.read & unread-count| RealtimeDispatcher
    RealtimeDispatcher -->|10. Syncs read state to other tabs| TabB

    RealtimeDispatcher -->|11. Evaluates Push Policies| PushService
    PushService --> Suppression & Consent & QuietHours
    PushService -->|12. Records Delivery to Subscriptions| PushSubTable
    PushService -->|13. WebPush VAPID Protocol| ServiceWorker
```

---

## 3. Core Architectural Decisions

### 3.1 Transport Selection: Server-Sent Events vs WebSockets
- **Decision**: Server-Sent Events (`text/event-stream`) was chosen as the primary transport.
- **Rationale**: HirrApp notifications are strictly server-to-client broadcasts (one-way). Client mutations (marking as read, deleting, updating preferences) are already cleanly modeled via RESTful HTTP endpoints (`PATCH /read`, `PATCH /unread`, `PUT /preferences`). Using WebSockets would introduce bidirectional state machines, custom framing, proxy upgrade issues, and unnecessary protocol overhead without providing architectural benefit.
- **SSE Benefits**: Native browser reconnects, simple HTTP/2 multiplexing, standard HTTP status codes, and zero third-party client library dependencies.

### 3.2 Ephemeral Stream Ticket Security Model
- **Problem**: Native browser `EventSource` cannot send custom headers (such as `Authorization: Bearer <jwt>`). Passing reusable JWTs in query parameters exposes tokens in proxy access logs, browser history, and APM telemetry.
- **Solution**: The client calls authenticated endpoint `POST /api/v1/notifications/stream-ticket` with standard Bearer authorization to obtain a single-use, 30-second cryptographic ticket.
- **Enforcement**: Once consumed by `GET /api/v1/notifications/stream?ticket=...`, the ticket is atomically invalidated in memory. Replay attempts receive HTTP 401 Unauthorized.

### 3.3 Authoritative Storage Invariant
- **Fundamental Rule**: Neither SSE nor Browser Push is an authoritative storage system.
- **Delivery Flow**: Real-time events contain only metadata (`notificationId`, `eventType`, `unreadCount`, `tenantId`, `correlationId`). When a client receives `notification.created` or `notification.inbox.changed`, it invalidates local cache or triggers a targeted fetch from the authoritative REST API (`/api/v1/notifications`).

---

## 4. Failure Modes & Architectural Trade-offs

| Failure Mode | Impact | Mitigation Strategy |
|:---|:---|:---|
| **SSE Connection Interruption** | Client misses incoming real-time notifications | Native EventSource reconnection with exponential backoff; triggers authoritative inbox refresh upon reconnect. |
| **Complete SSE Block (Proxy/Firewall)** | EventSource repeatedly fails to connect | Automatic fallback to bounded REST polling (every 30s while document is active). |
| **Worker Node Termination / Restart** | Active SSE streams close abruptly | Browsers reconnect automatically to another healthy instance via stream tickets; no lost notification state since state is in PostgreSQL. |
| **Zombie / Stale Client Sockets** | Exhaustion of server file descriptors and memory | Periodic heartbeat pings (`@Scheduled(fixedDelay = 15s)`), 120s idle timeout, and per-user connection limits (max 5). |
| **Browser Push Permission Denied** | Inability to deliver background push | Graceful degradation; user receives full notifications in-app via SSE and inbox feed. |

