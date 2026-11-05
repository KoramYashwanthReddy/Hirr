# Module 23 — Notification Inbox, Preferences, Read/Unread State, Quiet Hours, Consent & Digest Management Architecture

## 1. Architectural Purpose & Scope

Module 23 delivers an enterprise-grade notification consumption and governance experience within `services/hyrrapp-notification-service` (`com.hyrrapp.notification`). It bridges notification generation, delivery pipelines, and user-facing lifecycle management by implementing:

1. **Secure In-App Notification Inbox & Lifecycle**: Paged querying, category/type filtering, state transitions (`read`, `unread`, `mark-all-as-read`), and tenant-isolated unread counting.
2. **Channel & Purpose Preferences with Essential Exemption**: User-configurable in-app, email, SMS, and push channels with strict enforcement ensuring `ESSENTIAL_SECURITY_AND_COMPLIANCE` and `TRANSACTIONAL_OPERATIONAL` bypass marketing suppression.
3. **Timezone-Aware Quiet Hours Evaluation**: Localized quiet window calculation handling crossing midnight (e.g., 22:00 to 08:00), IANA timezone resolution with UTC fallback, and non-essential notification deferral.
4. **Digest Batch Management & Deduplication**: Scheduled and manual aggregation of low-priority or batched notifications into daily and weekly digest emails with strict idempotency and pre-send suppression checks.
5. **Session Synchronization & Accessibility**: Real-time cross-tab state reflection via DOM events, persistent unread badges, and WCAG 2.1 AA compliant UI elements.

---

## 2. End-to-End System Architecture

```mermaid
flowchart TD
    subgraph ClientLayer["Frontend Client Layer"]
        InboxUI["Notification Inbox UI (/user/notifications)"]
        SettingsUI["User Settings UI (/user/settings)"]
        Badge["Unread Count Badge"]
    end

    subgraph ApiLayer["Notification API Controllers"]
        NotifCtrl["NotificationController (/api/v1/notifications)"]
        PrefCtrl["NotificationPreferenceController (/api/v1/notifications/preferences)"]
        DigestCtrl["NotificationController (/api/v1/notifications/digests)"]
    end

    subgraph ServiceLayer["Domain & Evaluation Services"]
        NotifService["NotificationService / NotificationServiceImpl"]
        QuietHoursSvc["QuietHoursEvaluationService"]
        DigestSvc["NotificationDigestService"]
        PolicySvc["NotificationPolicyService (Module 17)"]
        SuppressionSvc["EmailSuppressionAndRecoveryService (Module 22)"]
        EmailDeliverySvc["EmailDeliveryService (Module 21)"]
    end

    subgraph PersistenceLayer["Dedicated PostgreSQL Storage (Port 5440)"]
        NotifTable[("notifications")]
        PrefTable[("notification_preferences")]
        DigestBatchTable[("notification_digest_batches")]
        DigestItemTable[("notification_digest_items")]
    end

    InboxUI -->|GET /api/v1/notifications?status&category| NotifCtrl
    InboxUI -->|PATCH /api/v1/notifications/{id}/read| NotifCtrl
    InboxUI -->|PATCH /api/v1/notifications/{id}/unread| NotifCtrl
    InboxUI -->|POST /api/v1/notifications/read-all| NotifCtrl
    SettingsUI -->|GET / PUT /api/v1/notifications/preferences| PrefCtrl
    SettingsUI -->|POST /api/v1/notifications/digests/trigger| DigestCtrl

    NotifCtrl --> NotifService
    PrefCtrl --> NotifService
    DigestCtrl --> DigestSvc

    NotifService --> QuietHoursSvc
    NotifService --> NotifTable
    NotifService --> PrefTable

    DigestSvc --> SuppressionSvc
    DigestSvc --> EmailDeliverySvc
    DigestSvc --> DigestBatchTable
    DigestSvc --> DigestItemTable
    DigestSvc --> NotifTable
```

---

## 3. Service Boundaries and Data Ownership

In accordance with HirrApp's microservice boundary rules:
- All inbox, preference, quiet-hours, and digest records reside exclusively inside `hyrrapp-notification-service`'s database (`hyrrapp_notification_db`).
- Monolith databases (`hyrrapp_db` on port 5432) and candidate/recruiter databases are never accessed or mutated directly.
- User identity is extracted strictly from verified JWT claims (`userId`, `companyId`, `role`) via Spring Security.
- Pre-send suppression and failover checks reuse Module 21 (`EmailDeliveryService`) and Module 22 (`EmailSuppressionAndRecoveryService`) without code duplication.

---

## 4. Key Database Schema Additions (Flyway V7)

```sql
-- Preference columns for quiet hours & digest
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_enabled BOOLEAN DEFAULT FALSE;
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_start VARCHAR(5) DEFAULT '22:00';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_end VARCHAR(5) DEFAULT '08:00';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS timezone VARCHAR(64) DEFAULT 'UTC';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS digest_enabled BOOLEAN DEFAULT FALSE;
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS digest_frequency VARCHAR(20) DEFAULT 'DAILY';

-- Digest aggregation tables
CREATE TABLE IF NOT EXISTS notification_digest_batches (
    id BIGSERIAL PRIMARY KEY,
    recipient_id BIGINT NOT NULL,
    company_id BIGINT,
    frequency VARCHAR(20) NOT NULL,
    batch_key VARCHAR(128) NOT NULL UNIQUE,
    item_count INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    delivery_status VARCHAR(64),
    window_start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    window_end_time TIMESTAMP WITH TIME ZONE NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS notification_digest_items (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL REFERENCES notification_digest_batches(id) ON DELETE CASCADE,
    notification_id BIGINT NOT NULL UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
```

