# Module 20 — Event Idempotency, Stale-State Ordering & Failure Handling

## 1. Idempotency & Duplicate Event Suppression

1. **Deterministic Workflow Idempotency Keys**:
   - [`NotificationEmailWorkflowOrchestrator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/NotificationEmailWorkflowOrchestrator.java) computes deterministic idempotency keys (`wf-<workflowKey>-<eventId>-u<recipientUserId>` or explicit caller `idempotencyKey`) and checks `notificationRepository.findByIdempotencyKey(...)` prior to creating any notification or rendering an email.
   - Replayed or retried events return `deduplicated = true` and `workflowDeliveryStatus = DEDUPLICATED_ALREADY_PROCESSED`.
2. **Email Channel Delivery Idempotency**:
   - [`EmailNotificationService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/EmailNotificationService.java) enforces secondary delivery-record idempotency (`email-<idempotencyKey>`) via `deliveryRecordRepository.findByIdempotencyKey(...)`, skipping duplicate SMTP dispatch when `status == DELIVERED`.
3. **Consumer Inbox Coordination**:
   - [`NotificationDomainEventConsumer`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationDomainEventConsumer.java) executes canonical `EventEnvelope` events through `NotificationConsumerInboxCoordinator.executeIdempotently(...)` (`notification_consumer_inbox` unique constraint `(event_id, consumer_name)`).

---

## 2. Stale-Schedule & No-Op Transition Protection

1. **No-Op Status Transitions (`SUPPRESSED_NO_OP_TRANSITION`)**:
   - For `WF_REC_APPLICATION_STATUS_CHANGED`, if `previousState` equals `newState`, the orchestrator suppresses execution immediately without creating a redundant notification.
2. **Stale Aggregate Version Suppression (`SUPPRESSED_STALE_EVENT`)**:
   - `NotificationEmailWorkflowOrchestrator` tracks the high-water `aggregateVersion` per `(category, aggregateId)`.
   - When an out-of-order interview reschedule event arrives with `aggregateVersion < currentHighWaterMark` (e.g., `v2` arriving after `v3` was already processed), the stale event is suppressed so candidates never receive superseded time slots.

---

## 3. Truthful Delivery Status Classification

Module 20 never claims an email was delivered externally when SMTP is disabled:
- `DELIVERED`: `hyrrapp.email.enabled=true` and `JavaMailSender` completed dispatch.
- `SIMULATED_DELIVERY_DISABLED`: Notification intent persisted and email rendered with SHA-256 content digest, while external SMTP dispatch is disabled (`hyrrapp.email.enabled=false`).
- `SUPPRESSED_BY_POLICY_OR_CONSENT`: Suppressed by Module 17 policy or Module 15 recipient consent.
- `SUPPRESSED_NO_OP_TRANSITION` / `SUPPRESSED_STALE_EVENT` / `DEDUPLICATED_ALREADY_PROCESSED`.

