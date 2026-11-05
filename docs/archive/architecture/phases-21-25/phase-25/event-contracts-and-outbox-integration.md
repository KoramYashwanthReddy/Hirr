# Module 25 — Event Contracts and Outbox Integration Architecture

## 1. Domain Event Integration & Outbox Alignment

Module 25 integrates with the transactional outbox and event processing pipeline established in Modules 11–13.

### Core Architectural Principle
A real-time notification event must **never be emitted before the underlying database transaction commits**. If an event is dispatched to connected browsers before `notificationRepository.save(notification)` commits, a client requesting the notification details from `/api/v1/notifications/{id}` could receive an HTTP 404 (race condition).

---

## 2. Real-Time Event Contract Schema

All real-time events conform to a normalized, versioned JSON schema defined in `com.hyrrapp.notification.dto.RealtimeEvent`.

### JSON Schema Specification
```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "title": "RealtimeEvent",
  "type": "object",
  "required": ["eventId", "eventType", "schemaVersion", "timestamp"],
  "properties": {
    "eventId": {
      "type": "string",
      "format": "uuid",
      "description": "Unique event identifier"
    },
    "eventType": {
      "type": "string",
      "enum": [
        "connected",
        "notification.created",
        "notification.read",
        "notification.unread",
        "notification.unread-count.changed",
        "notification.inbox.changed",
        "heartbeat",
        "ping"
      ]
    },
    "schemaVersion": {
      "type": "integer",
      "default": 1
    },
    "notificationId": {
      "type": ["integer", "null"],
      "description": "Unique notification ID (if applicable)"
    },
    "unreadCount": {
      "type": ["integer", "null"],
      "description": "Current authoritative unread count"
    },
    "tenantId": {
      "type": ["integer", "null"],
      "description": "Owning tenant context"
    },
    "timestamp": {
      "type": "string",
      "format": "date-time"
    },
    "correlationId": {
      "type": ["string", "null"]
    },
    "reason": {
      "type": ["string", "null"]
    }
  },
  "additionalProperties": false
}
```

### Privacy & Sensitive Data Safeguards
Under no circumstances do real-time event payloads contain:
- Recipient email addresses or phone numbers.
- Candidate resumes or interview transcripts.
- Passwords, secret keys, or JWT tokens.
- Internal exception stack traces.

---

## 3. Transactional Boundary & Event Order

Within `NotificationServiceImpl`:
```java
@Transactional
public NotificationResponse createNotification(CreateNotificationCommand command) {
    // 1. Evaluate policies & consent
    // 2. Persist notification to PostgreSQL (durable inbox)
    Notification saved = notificationRepository.save(notification);
    
    // 3. Post-commit event emission:
    NotificationResponse response = NotificationResponse.fromEntity(saved);
    realtimeNotificationService.sendRealtimeNotification(userId, response);
    
    long unread = notificationRepository.countTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId);
    realtimeNotificationService.sendUnreadCountUpdate(userId, unread);
    
    return response;
}
```
Because the method executes within `@Transactional`, Spring Data JPA guarantees database persistence before the controller responds.

---

## 4. Multi-Instance Fanout Strategy

In a distributed deployment with multiple instances of `hyrrapp-notification-service`:
1. **Local Mode (Default)**:
   - `SseConnectionRegistry` maintains in-memory connections for the current pod.
   - Ideal for single-node deployments, dev, and test environments.
2. **Distributed Redis Pub/Sub Mode**:
   - Channel: `hyrrapp:notifications:realtime`
   - When an instance emits a real-time event, it publishes the serialized `RealtimeEvent` to Redis.
   - All subscriber instances receive the message. If an instance has an active SSE connection for `userId`, it delivers the event. If not, it drops the message without overhead.
   - **Important Constraint**: Redis Pub/Sub is ephemeral. It is used strictly for message fanout across pods, NOT for durable storage or historical replay.

