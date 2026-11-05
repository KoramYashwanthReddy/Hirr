# Module 25 — Cross-Device Synchronization and Replay Architecture

## 1. Overview & Problem Definition

In an enterprise recruitment application, a user often accesses HirrApp across multiple devices simultaneously:
- A laptop with two open tabs (Candidate Search and Job Applications).
- A mobile phone or tablet.

Without cross-device synchronization:
- Marking a notification as read on a mobile device leaves the unread badge displaying stale counts on the laptop.
- Clicking "Mark All as Read" on Tab 1 leaves Tab 2 showing unread dots until a full manual page refresh.
- Optimistic local state updates risk overwriting newer server-side changes.

Module 25 implements **real-time bidirectional state reconciliation backed by the persistent notification inbox**.

---

## 2. Synchronization Data Flow

```mermaid
sequenceDiagram
    autonumber
    participant DeviceA as Device A (Mobile)
    participant Backend as Notification Service
    participant DB as PostgreSQL (Authoritative Inbox)
    participant DeviceB as Device B (Laptop Tab 1)
    participant DeviceC as Device C (Laptop Tab 2)

    Note over DeviceA,DeviceC: User is signed in on 3 sessions. All have active SSE streams.
    DeviceA->>Backend: PATCH /api/v1/notifications/101/read (User ID: 801)
    Backend->>DB: UPDATE notifications SET status='READ', read_at=NOW() WHERE id=101
    Backend->>DB: SELECT count(*) FROM notifications WHERE user_id=801 AND status='UNREAD'
    DB-->>Backend: Returns authoritative unread count = 2

    Note over Backend,DeviceC: Realtime Broadcaster Fanout
    Backend->>Backend: SseConnectionRegistry.sendEventToUser(801, event)
    Backend-->>DeviceB: SSE event: notification.read\ndata: {"notificationId":101,"unreadCount":2}\n\n
    Backend-->>DeviceC: SSE event: notification.read\ndata: {"notificationId":101,"unreadCount":2}\n\n
    
    Note over DeviceB,DeviceC: In-Browser Reactive Updates (No Reload Required)
    DeviceB->>DeviceB: Remove unread class from notif-item-101; update topbar badge to '2'
    DeviceC->>DeviceC: Remove unread class from notif-item-101; update topbar badge to '2'
```

---

## 3. Supported Real-Time Synchronization Events

| Event Type | Triggering Operation | Payload Fields | Client Reactive Action |
|:---|:---|:---|:---|
| `notification.created` | New notification created | `notificationId`, `tenantId`, `correlationId` | Prepend new notification item or invoke `loadNotifications()` to refresh feed. |
| `notification.read` | User marked item as read | `notificationId`, `unreadCount`, `tenantId` | Remove `.unread` class, hide unread dot, toggle button text to 'Mark unread', update unread counter badge. |
| `notification.unread` | User marked item as unread | `notificationId`, `unreadCount`, `tenantId` | Add `.unread` class, show unread dot, toggle button text to 'Mark read', update unread counter badge. |
| `notification.unread-count.changed` | Count changed without single item mutation | `unreadCount`, `tenantId` | Update topbar counter badge and unread filter chip immediately. |
| `notification.inbox.changed` | `markAllAsRead` or `deleteNotification` | `unreadCount`, `reason`, `tenantId` | Refresh feed list from REST API; update all unread badges to match new authoritative count. |
| `ping` | Scheduled 15s heartbeat | None | Keep-alive check; prevents socket timeout. |

---

## 4. Concurrency & Optimistic State Rules

To prevent split-brain synchronization or race conditions between devices:
1. **Server-Side Authoritative Counts**: The client never calculates unread counts based purely on in-memory DOM items. Every synchronization event carries the exact server-calculated `unreadCount` derived from PostgreSQL (`countTenantSafeByUserIdAndStatus`).
2. **Deterministic IDs**: Every DOM item is identified by `notif-item-${id}` and `data-id="${id}"`, enabling exact DOM node updates without re-rendering the whole page.
3. **Reconnect Reconciliation**: When an SSE stream reconnects after network loss or sleep mode, the frontend executes `loadNotifications()`. This fetches the current authoritative page from the REST API, reconciling any events that occurred while the device was offline.

---

## 5. Event Replay Limitations

In Module 25:
- Reconnection does not rely on an unbounded in-memory replay buffer. Memory replay buffers risk Out-Of-Memory (OOM) errors during prolonged network disconnects.
- Instead, HirrApp implements **State Reconciliation via Authoritative REST Refresh**. Reconnecting clients receive the latest unread count and trigger a delta query to the persisted inbox. This ensures 100% data consistency even if an offline interval lasted hours or days.

