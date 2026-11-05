# Module 25 — Frontend Integration and Fallback Architecture

## 1. Overview & Technology Constraints

In strict compliance with HirrApp architecture standards:
- **Zero Framework Rule**: The frontend uses standard HTML5, CSS3, and modern Vanilla JavaScript (ES modules). No React, Vue, Angular, or external UI libraries are introduced.
- **Progressive Enhancement**: Real-time features enhance the user experience when available, but the application remains fully functional if SSE or service workers are blocked.

---

## 2. Frontend Assets Changed & Added

1. **`frontend/app/user/notifications/notifications.api.js`**:
   - Added `getStreamTicket()`: Calls `POST /api/notifications/stream-ticket`.
   - Added `getVapidPublicKey()`: Calls `GET /api/notifications/push/vapid-public-key`.
   - Added `subscribePush(subData)`: Calls `POST /api/notifications/push/subscribe`.
   - Added `unsubscribePush(endpoint)`: Calls `DELETE /api/notifications/push/unsubscribe`.
2. **`frontend/app/user/notifications/notifications.js`**:
   - Integrated `initRealtimeStream()`: Manages `EventSource` lifecycle, ticket exchange, event handling, and exponential backoff.
   - Integrated `setupPushOptIn()`: Registers `sw.js` and manages browser PushManager subscriptions.
   - Enhanced `createNotificationItemElement()`: Added `id="notif-item-${id}"` for direct element targeting.
   - Safe DOM rendering: All text and attribute insertions use `escapeHtml()` or standard text node setters (`textContent`), preventing Cross-Site Scripting (XSS).
3. **`frontend/sw.js`**:
   - Service worker script handling `push` and `notificationclick` events.

---

## 3. Real-Time SSE Lifecycle Implementation

### 3.1 Establishing Connection
```javascript
async function initRealtimeStream() {
    if (!('EventSource' in window)) {
        startFallbackPolling();
        return;
    }
    const ticketRes = await notificationsApi.getStreamTicket();
    const ticket = ticketRes.data.ticket;
    const streamUrl = `/api/notifications/stream?ticket=${encodeURIComponent(ticket)}`;
    realtimeEventSource = new EventSource(streamUrl);
    // register event listeners...
}
```

### 3.2 Reconnection with Exponential Backoff
When a disconnect occurs:
```javascript
realtimeEventSource.onerror = (err) => {
    realtimeEventSource.close();
    scheduleSseReconnect();
};

function scheduleSseReconnect() {
    sseReconnectAttempts++;
    if (sseReconnectAttempts > 5) {
        startFallbackPolling();
        return;
    }
    const delayMs = Math.min(30000, 2000 * Math.pow(2, sseReconnectAttempts - 1));
    sseReconnectTimer = setTimeout(initRealtimeStream, delayMs);
}
```

### 3.3 Resource Cleanup
To prevent dangling HTTP connections:
```javascript
window.addEventListener('beforeunload', () => {
    if (realtimeEventSource) {
        realtimeEventSource.close();
        realtimeEventSource = null;
    }
    stopFallbackPolling();
});
```

---

## 4. REST Polling Fallback Strategy

If `EventSource` is unsupported or fails more than 5 consecutive times (e.g. corporate proxy blocking streaming responses):
1. `startFallbackPolling()` begins an interval timer.
2. Every 30 seconds, it queries `notificationsApi.getUnreadCount()`.
3. To save client battery and server CPU, polling is paused whenever the user switches away from the browser tab (`document.hidden === true`).
4. As soon as the tab becomes visible again, an immediate check is executed.

