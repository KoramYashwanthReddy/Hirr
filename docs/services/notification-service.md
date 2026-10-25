# Notification & Delivery Microservice

## 1. Overview

The **Notification Service** (`hyrrapp-notification-service`) operates autonomously on port **8082**. It handles event-driven notifications across multiple delivery channels (Email, SMS, In-App Alerts) and maintains an audit log of delivery events.

---

## 2. Endpoints & API Contract

### Public Ingress (Routed via Edge Gateway)
* `GET /api/v1/notifications?email={email}`: Retrieves notification history for an authenticated user.
  - Security: Filters by authenticated user context; strips non-tenant events.
* `GET /api/v1/notifications/unread-count`: Returns the unread notification badge count.

### Private Inter-Service (HMAC Signed)
* `POST /internal/notification/dispatch`: Receives async notification requests from other microservices or the core monolith.
  - Headers:
    - `X-Internal-Timestamp`: Epoch timestamp (ms)
    - `X-Internal-Signature`: HMAC-SHA256 signature
    - `X-Caller-Service`: Sending service identifier (e.g., `hyrrapp-billing-service`)
  - Body:
    ```json
    {
      "eventType": "SUBSCRIPTION_RENEWED",
      "recipientEmail": "candidate.yash@example.com",
      "recipientName": "Yashwanth Reddy",
      "channel": "EMAIL",
      "payload": {
        "plan": "PRO",
        "amount": 15
      }
    }
    ```
  - Response: HTTP `200 OK` + generated notification ID.
