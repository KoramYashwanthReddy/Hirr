# Notification Delivery Channel Catalog

## 1. Overview & Transport Boundaries

The **Notification Delivery Channel Catalog** defines the official taxonomy of communication mediums supported across the HirrApp notification platform. It cleanly isolates **transport implementation details** from **business notification intent**, preventing vendor lock-in and allowing modular activation of channels as the platform scales.

```
+-------------------------------------------------------------------------+
|                       HirrApp Delivery Channels                         |
+-------------------------------------------------------------------------+
| Operational Transports:                                                 |
|   [IN_APP]    -> PostgreSQL Database Inbox Storage                      |
|   [EMAIL]     -> Transactional SMTP / AWS SES Outbound Engine           |
|   [WEBSOCKET] -> Live Active Browser SSE / WebSocket Connection         |
|   [WEBHOOK]   -> HMAC-Signed HTTP/HTTPS POST Dispatch                   |
|                                                                         |
| Planned Transports (Roadmap):                                           |
|   [SMS]       -> Cellular SMS Gateway (Roadmap Module 22)               |
|   [PUSH]      -> WebPush / APNs / FCM Services (Roadmap Module 25)      |
+-------------------------------------------------------------------------+
```

---

## 2. Channel Catalog Specification

| Channel | Display Name | Operational Status | Technical Prerequisite | Recipient Endpoint Required | Target Endpoint Field | Quiet Hours Applicable | Realtime Delivery |
|---|---|---|---|---|---|---|---|
| `IN_APP` | In-App Notification Inbox | **OPERATIONAL** | Valid recipient user ID | No | `userId` | No | No (polled/inbox) |
| `EMAIL` | Transactional Outbound Email | **OPERATIONAL** | RFC-5322 valid email address | **Yes** | `userEmail` | **Yes** | No (async queue) |
| `WEBSOCKET` | Real-Time WebSocket / SSE | **OPERATIONAL** | Active connected WebSocket session | No | `userId` | No | **Yes** |
| `WEBHOOK` | Enterprise Outbound Webhook | **OPERATIONAL** | Valid HTTP/HTTPS endpoint URL | **Yes** | `webhookUrl` | No | **Yes** |
| `SMS` | SMS Mobile Text Messaging | *PLANNED* (Module 22) | E.164 formatted telephone number | **Yes** | `phoneNumber` | **Yes** | **Yes** |
| `PUSH` | Browser & Mobile Push Notifications | *PLANNED* (Module 25) | Valid VAPID push token / device endpoint | **Yes** | `deviceToken` | **Yes** | **Yes** |

---

## 3. Technical Prerequisites & Validation

Each delivery channel specifies strict operational preconditions evaluated prior to queueing or dispatch:

### 3.1 EMAIL Channel
- **Prerequisite:** Valid RFC-5322 email string.
- **Validation Engine:** `Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")`.
- **Failure Code:** `MISSING_EMAIL_ADDRESS`.

### 3.2 WEBHOOK Channel
- **Prerequisite:** Secure target URL starting with `http://` or `https://`.
- **Security Control:** Prevents local SSRF loops (`localhost`, `127.0.0.1`, `169.254.169.254` blocked in dispatch transport).
- **Failure Code:** `MISSING_WEBHOOK_URL`.

### 3.3 IN_APP & WEBSOCKET Channels
- **Prerequisite:** Non-null recipient user identifier (`userId`).
- **Validation:** Ensures recipient is a registered tenant user.
- **Failure Code:** `MISSING_USER_ID`.

### 3.4 SMS & PUSH Channels
- **Operational Guard:** The catalog explicitly marks `SMS` and `PUSH` as non-operational in current microservice builds.
- **Evaluation Enforcement:** Any delivery attempt returns `CHANNEL_NOT_OPERATIONAL` without attempting network socket allocation.

---

## 4. REST Inspection API

Channel definitions are exposed to authenticated services and client frontends via:
- `GET /api/v1/notification-catalog/channels`
- `GET /api/v1/notification-catalog/channels/{channel}`

