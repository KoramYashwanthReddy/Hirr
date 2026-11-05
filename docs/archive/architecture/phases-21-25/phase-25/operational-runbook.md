# Module 25 — Operational Runbook & SRE Troubleshooting Guide

## 1. Overview & Operational Responsibilities

This runbook guides Site Reliability Engineers (SREs), DevOps personnel, and system administrators operating the real-time notification subsystem of `services/hyrrapp-notification-service`.

---

## 2. Configuration Properties Reference

All Module 25 configuration properties are externalized in `application.yaml` with production-safe defaults:

| Property | Environment Variable | Default Value | Description |
|:---|:---|:---:|:---|
| `hyrrapp.notification.sse.ticket-validity-seconds` | `HIRR_NOTIFICATION_SSE_TICKET_TTL` | `30` | Lifetime of single-use stream tickets in seconds |
| `hyrrapp.notification.sse.timeout-ms` | `HIRR_NOTIFICATION_SSE_TIMEOUT_MS` | `120000` | SseEmitter socket timeout before graceful refresh |
| `hyrrapp.notification.sse.heartbeat-interval-ms` | `HIRR_NOTIFICATION_SSE_HEARTBEAT_MS` | `15000` | Frequency of ping events to prevent proxy timeouts |
| `hyrrapp.notification.sse.max-connections-per-user` | `HIRR_NOTIFICATION_SSE_MAX_USER_CONNS` | `5` | Maximum simultaneous streams per user ID |
| `hyrrapp.notification.sse.max-total-connections` | `HIRR_NOTIFICATION_SSE_MAX_TOTAL_CONNS` | `5000` | Maximum simultaneous global streams per pod |
| `hyrrapp.notification.push.enabled` | `HIRR_NOTIFICATION_PUSH_ENABLED` | `false` | Global feature flag for browser push delivery |
| `hyrrapp.notification.push.vapid-public-key` | `HIRR_NOTIFICATION_VAPID_PUBLIC_KEY` | *(Placeholder)* | VAPID public key advertised to browsers |
| `hyrrapp.notification.push.vapid-private-key` | `HIRR_NOTIFICATION_VAPID_PRIVATE_KEY` | `""` | VAPID private signing key (kept secret) |
| `hyrrapp.notification.push.subject` | `HIRR_NOTIFICATION_VAPID_SUBJECT` | `mailto:...` | Contact email or URL required by push services |

---

## 3. Real-Time Telemetry & Monitoring

### Metrics Endpoint
- **URL**: `GET /api/v1/notifications/realtime/metrics`
- **Output**:
  ```json
  {
    "success": true,
    "data": {
      "activeConnections": 142,
      "activeUsers": 89,
      "totalConnectionsEstablished": 1540,
      "totalDisconnections": 1398,
      "totalEventsDispatched": 4920,
      "heartbeatsSent": 12840
    }
  }
  ```

### Critical SRE Alert Thresholds
- **High Global SSE Connection Saturation**: `activeConnections > 4,500` (90% capacity).
  - *Action*: Scale horizontal notification service pods via Kubernetes HPA.
- **Heartbeat Dispatch Failure Spike**: $> 50$ heartbeat drops per minute.
  - *Action*: Check network connectivity, proxy buffer configurations, or load balancer health.
- **Push Delivery Rejections**: Surge in 410 Gone / 404 Not Found from FCM / Mozilla push services.
  - *Action*: Stale subscriptions are being cleaned up; verify that expired endpoints are transitioning to `EXPIRED` status.

---

## 4. Troubleshooting Procedures

### 4.1 Issue: SSE Streams Close Abruptly Every 60 Seconds
- **Root Cause**: An intermediate load balancer or reverse proxy (e.g. AWS ALB, NGINX, Cloudflare) has an idle timeout of 60s and drops connections with no HTTP request activity.
- **Resolution**:
  1. Confirm that heartbeat interval is set to $\le 15$ seconds (`hyrrapp.notification.sse.heartbeat-interval-ms=15000`).
  2. In NGINX, verify: `proxy_read_timeout 3600s; proxy_buffering off;`.

### 4.2 Issue: Browsers Fail to Connect with HTTP 401 Unauthorized
- **Root Cause**: Clock skew between servers causing stream tickets to expire before the client completes the handshake, or the client attempted to reuse a previously consumed ticket.
- **Resolution**:
  1. Verify NTP server synchronization across pods.
  2. Inspect client logs to ensure `POST /stream-ticket` is called immediately prior to `new EventSource(...)` without caching the ticket ID.

### 4.3 Issue: Database Port Safeguard Verification
- **Port Invariant**: PostgreSQL in production operates on standard port **5432**.
- **Runbook Rule**: Test environments and Testcontainers use dynamic ephemeral ports (e.g. 5440). **Never modify production configuration or `application.yaml` to point away from port 5432.**

