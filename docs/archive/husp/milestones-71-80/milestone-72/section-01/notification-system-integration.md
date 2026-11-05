# HirrApp Unified Search Platform (HUSP) — Module 72
## Notification System Integration

### 1. Integration Scope

When newly matching candidates, jobs, or opportunities are identified during an automated or manual alert evaluation, Module 72 dispatches notifications via HirrApp's canonical `NotificationService`.

### 2. Notification Dispatch Flow

```
+-------------------------------------------------------------------------------+
|                      SavedSearchServiceImpl.evaluateAlert                     |
+---------------------------------------+---------------------------------------+
                                        |
                   New results found? (count > 0)
                                        | Yes
                                        v
+-------------------------------------------------------------------------------+
|                     Build CreateNotificationCommand                           |
|  - userId: search.getOwnerUserId()                                            |
|  - type: NotificationType.JOB_ALERT                                           |
|  - title: "New matching results found"                                        |
|  - message: "Your saved search \"...\" has X new matching results."           |
|  - relatedResourceType: RelatedResourceType.JOB_ALERT                         |
|  - relatedResourceId: search.getId()                                          |
|  - idempotencyKey: "search_alert_" + search.getId() + "_" + executionId       |
+---------------------------------------+---------------------------------------+
                                        |
                                        v
+-------------------------------------------------------------------------------+
|                   notificationService.createNotification(command)             |
|       - In-App Notification Center delivery                                   |
|       - Email notification dispatch (for IN_APP_AND_EMAIL or EMAIL_ONLY)      |
+---------------------------------------+---------------------------------------+
                                        |
                                        v
+-------------------------------------------------------------------------------+
|                      Update Execution History & Delivery Ledger               |
|  - notificationStatus = 'SENT'                                                |
|  - search.setLastNotifiedAt(LocalDateTime.now())                              |
+-------------------------------------------------------------------------------+
```

### 3. Notification Channels

Module 72 supports three configurable channels:
1. `IN_APP_AND_EMAIL` (Default): Pushes to user notification inbox and dispatches transactional email.
2. `IN_APP_ONLY`: Pushes exclusively to the in-app notification center.
3. `EMAIL_ONLY`: Sends email notifications only.

### 4. Zero Duplicate Delivery Guarantee

1. Deduplication ledger ensures only unnotified result IDs trigger a notification.
2. `idempotencyKey` on `CreateNotificationCommand` prevents repeat notification delivery if a worker re-tries a batch during transient network blips.

