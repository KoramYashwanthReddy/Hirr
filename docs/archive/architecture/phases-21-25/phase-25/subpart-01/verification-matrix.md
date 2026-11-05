# Module 25 — Verification Matrix

The following matrix documents each technical and operational requirement of HirrApp Module 25, cross-referencing implementation evidence, verification test results, status, and production readiness.

| Requirement | Evidence | Status | Gap or Blocker | Next Action |
|:---|:---|:---:|:---|:---|
| **1. Server-Sent Events (SSE) Transport** | Implemented `SseConnectionRegistry` and `GET /api/v1/notifications/stream` | **PASS** | None | Maintain proxy timeout alignment ($\ge 60\text{s}$) in production reverse proxies |
| **2. Ephemeral Single-Use Stream Tickets** | `SseStreamTicketService` generates 30s single-use tokens; consumed atomically | **PASS** | None; zero JWT credential leakage in URL logs | Continue periodic 60s memory eviction |
| **3. Real-Time Notification Delivery** | `RealtimeNotificationService` dispatches `notification.created` upon creation | **PASS** | None; payload privacy enforced | Integrate WebSocket only if bidirectional requirements arise in later roadmap |
| **4. User & Tenant Isolation** | `testUserIsolationOnSseDispatch` and tenant scoping on streams | **PASS** | None; zero cross-user or cross-tenant data leakage | Maintain mandatory tenant ID checks on all stream endpoints |
| **5. Cross-Device Read Synchronization** | `markAsRead` emits `notification.read` and server-calculated unread count | **PASS** | None; updates other open tabs without manual reload | Maintain deterministic element ID binding in frontend |
| **6. Cross-Device Unread Restoration** | `markAsUnread` emits `notification.unread` and server-calculated unread count | **PASS** | None; synchronizes unread dot and buttons across devices | Reconcile on reconnect via `loadNotifications()` |
| **7. Cross-Device Bulk Read Synchronization** | `markAllAsRead` emits `notification.inbox.changed` and updates count to 0 | **PASS** | None | Keep batch limit bounded in DB |
| **8. SSE Connection Heartbeat Pings** | Scheduled 15s ping task delivers keep-alive frames | **PASS** | None; socket broken pipe cleaned up gracefully | Adjust interval if intermediate proxies enforce shorter timeouts |
| **9. Browser Push Subscription Registration** | `POST /api/v1/notifications/push/subscribe` persists to `notification_push_subscriptions` | **PASS** | None; deduplication by `(user_id, endpoint)` verified | Ensure VAPID keys injected via env vars in prod |
| **10. Browser Push Unsubscribe** | `DELETE /api/v1/notifications/push/unsubscribe` updates status to `UNSUBSCRIBED` | **PASS** | None | Clean up records past 180 days via data retention jobs |
| **11. Push Pre-Flight Suppression Check** | Suppression check (Module 22) halts push for bounced/complaint emails | **PASS** | None; suppressed emails halted before dispatch | Respect global and tenant suppression lists |
| **12. Push Pre-Flight Consent Check** | Consent evaluation (Module 15) halts push for opted-out users | **PASS** | None; privacy consent respected | Honor communication purpose classifications |
| **13. Push Pre-Flight Quiet Hours Check** | Quiet hours service (Module 23) suppresses non-critical push at night | **PASS** | None; nighttime disturbance prevented | User localized timezone evaluated |
| **14. Frontend Vanilla JS Integration** | `notifications.js` handles SSE stream, reconnects, and push subscription | **PASS** | None; zero framework dependencies | Service worker registered at `/sw.js` |
| **15. REST Polling Fallback** | `notifications.js` falls back to 30s unread polling if SSE fails or is blocked | **PASS** | None; pauses polling when document is hidden | Keep polling intervals bounded |
| **16. Telemetry & Operational Metrics** | `GET /api/v1/notifications/realtime/metrics` exposes active stream counters | **PASS** | None | Connect to Prometheus Actuator scraper |
| **17. Database Migration & Safety** | `V9__module25_realtime_sse_and_push_subscriptions.sql` added; port 5432 preserved | **PASS** | None; PostgreSQL port 5432 untouched | Run migration on staging prior to production launch |
| **18. Production Push Delivery Verification** | Real push delivery to OS notification tray via commercial push service | **PARTIAL** | Blocked on production HTTPS domain and real VAPID keys from Google/Mozilla | Provide valid VAPID private key and domain certificate in prod environment |

