# Notification Feature Catalog Architecture

## 1. Overview & Architectural Role

The **Notification Feature Catalog** is the canonical, centralized registry defining all notification capabilities, business purposes, and policy constraints across the HirrApp microservices ecosystem. Prior to Module 27, notification routing and eligibility logic were dispersed across event handlers, preference checks, and dispatch services. Module 27 establishes a single source of truth that decouples **canonical feature definitions** from **runtime delivery state** and prevents duplicate subscription billing evaluations.

```
                      +---------------------------------------+
                      |       Notification Feature Catalog    |
                      |   (Canonical Immutable Registry)      |
                      +---------------------------------------+
                                          |
        +---------------------------------+---------------------------------+
        |                                 |                                 |
        v                                 v                                 v
+------------------+            +-------------------+             +------------------+
| Security Alerts  |            | Recruitment Events|             | System/Billing   |
| (Mandatory P0)   |            | (Transactional P1)|             | (Lifecycle P2)   |
| tpl-auth-sec-v1  |            | tpl-recruitment-v1|             | tpl-sub-status-v1|
+------------------+            +-------------------+             +------------------+
```

---

## 2. Canonical Feature Registry

The catalog maintains 12 core notification features across 6 functional domains:

| Feature Identifier | Display Name | Category | Communication Purpose | Default Channel | Supported Channels | Mandatory Security | Quiet Hours |
|---|---|---|---|---|---|---|---|
| `AUTH_ACCOUNT_SECURITY` | Account Security & Integrity Alerts | `SECURITY` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `EMAIL` | `IN_APP`, `EMAIL`, `WEBSOCKET` | **Yes** | No |
| `AUTH_PASSWORD_RESET` | Authentication & Password Verification | `SECURITY` | `ESSENTIAL_SECURITY_AND_COMPLIANCE` | `EMAIL` | `IN_APP`, `EMAIL` | **Yes** | No |
| `RECRUITMENT_APPLICATION_UPDATE` | Recruitment Application Pipeline Updates | `RECRUITMENT` | `RECRUITMENT_TRANSACTIONAL` | `IN_APP` | `IN_APP`, `EMAIL`, `WEBSOCKET` | No | **Yes** |
| `INTERVIEW_SCHEDULING` | Interview Scheduling & Lifecycle | `RECRUITMENT` | `RECRUITMENT_TRANSACTIONAL` | `EMAIL` | `IN_APP`, `EMAIL`, `WEBSOCKET` | No | **Yes** |
| `INTERVIEW_REMINDER` | Interview Time-Sensitive Reminders | `RECRUITMENT` | `SCHEDULE_AND_REMINDER` | `IN_APP` | `IN_APP`, `EMAIL`, `WEBSOCKET`, `SMS` | No | **Yes** |
| `VERIFICATION_GOVERNANCE` | Company KYC & Verification Governance | `GOVERNANCE` | `VERIFICATION_WORKFLOW` | `IN_APP` | `IN_APP`, `EMAIL`, `WEBSOCKET` | No | **Yes** |
| `SUBSCRIPTION_LIFECYCLE` | Subscription & Billing Lifecycle Notifications | `BILLING_SUBSCRIPTION` | `RECRUITMENT_TRANSACTIONAL` | `EMAIL` | `IN_APP`, `EMAIL` | No | **Yes** |
| `CALENDAR_EVENT` | Calendar Scheduling & Participant Notifications | `CALENDAR` | `SCHEDULE_AND_REMINDER` | `IN_APP` | `IN_APP`, `EMAIL`, `WEBSOCKET` | No | **Yes** |
| `COMMUNICATION_DIGEST` | Aggregated Notification Digest | `COMMUNICATION` | `OPTIONAL_GENERAL_AND_SOCIAL` | `EMAIL` | `EMAIL` | No | **Yes** |
| `MESSAGING_REALTIME` | Real-Time In-Browser Messaging | `COMMUNICATION` | `RECRUITMENT_TRANSACTIONAL` | `WEBSOCKET` | `WEBSOCKET`, `IN_APP` | No | No |
| `ENTERPRISE_WEBHOOK` | Enterprise Outbound Webhooks | `INTEGRATION` | `RECRUITMENT_TRANSACTIONAL` | `WEBHOOK` | `WEBHOOK` | No | No |
| `GENERAL_ANNOUNCEMENT` | Platform Broadcasts & Announcements | `SYSTEM` | `OPTIONAL_GENERAL_AND_SOCIAL` | `IN_APP` | `IN_APP`, `EMAIL` | No | **Yes** |

---

## 3. Immutability & Thread Safety

- **Initialization:** Features are registered upon Spring application startup in `@PostConstruct` of `NotificationFeatureCatalogImpl`.
- **Integrity Verification:** A startup validation loop confirms that:
  1. Every feature specifies at least one supported channel.
  2. The default channel is a member of the supported channel set.
  3. Every feature specifies a valid `requiredTemplateId` starting with `tpl-`.
  4. Any feature declaring an entitlement dependency uses the `ENT_` naming prefix.
  5. Mandatory security features never permit quiet hours deferral and strictly carry the `ESSENTIAL_SECURITY_AND_COMPLIANCE` purpose.
- **Unmodifiable Views:** Catalog collections (`getSupportedChannels()`, `getAssociatedNotificationTypes()`) return unmodifiable views via `Collections.unmodifiableSet(...)`.

---

## 4. Separation from Delivery State

Runtime notification attempts, delivery records, retry state, and provider outcomes are stored in `NotificationDeliveryRecord` and `Notification` entities. The feature catalog remains purely static and metadata-driven, ensuring zero database migration lockups, zero dirty read hazards, and high-throughput thread-safe lookups in sub-millisecond time.

