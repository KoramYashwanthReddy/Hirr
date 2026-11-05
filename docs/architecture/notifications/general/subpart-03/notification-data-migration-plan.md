# Notification & Email Data Migration & Ownership Transfer Plan

**Document Reference:** `HIRR-NOTIF-MOD-04-MIGRATION-PLAN`  
**Module Identifier:** `Module 04` (Fixed 50-Module Roadmap)  
**Target Subsystems:** Monolith Data Extraction -> Microservice Autonomous Storage  
**Author:** Principal Database Architect & Release Engineer  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 04  

---

## 1. Ownership Transfer Architecture (Monolith -> Microservice)

The migration of notification responsibilities from the monolith kernel to `hyrrapp-notification-service` requires a safe, zero-downtime, 4-phase transition plan.

```
[Phase 1: Dual-Write / Outbox] ──▶ [Phase 2: Historical Backfill] ──▶ [Phase 3: Gateway Cutover] ──▶ [Phase 4: Monolith Deprecation]
  - Monolith writes Outbox           - Copy historical notifications   - Gateway routes to :8082      - Drop monolith tables
  - Microservice ingests events      - Reconcile checksums             - Microservice is SSOT         - Prune 76 caller classes
```

---

## 2. Phase-by-Phase Migration Execution Plan

### Phase 1: Asynchronous Event Decoupling (Non-Breaking)
1. In the monolith, update `NotificationServiceImpl` to write to a local `outbox_events` table within the same transaction as application/interview status changes.
2. The Outbox Poller streams events (`NotificationRequestedEvent`) to Kafka topic `hyrrapp.domain.events`.
3. `hyrrapp-notification-service` consumes events, deduplicates against `notification_inbox_events`, and writes records to `notification_db.notifications`.
4. *Result:* Monolith continues reading legacy data; microservice builds mirror data in real time.

### Phase 2: Historical Data Backfill & Reconciliation
1. Execute an offline backfill script migrating user notification preferences and unread notifications from `PUBLIC.NOTIFICATIONS` to `notification_db.notifications`.
2. Map `PUBLIC.NOTIFICATIONS.USER_ID` directly to `notification_db.notifications.user_id` as a scalar `BIGINT`.
3. Checksum verification: Assert that for every active user, `COUNT(unread)` matches across both databases.

### Phase 3: Traffic Cutover (Zero-Downtime)
1. Set `gateway.cutover-notification: true` in `services/hyrrapp-gateway/src/main/resources/application.yaml`.
2. All user HTTP requests (`/api/notifications/**`, `/api/notification-preferences/**`) and SSE connections terminate at the microservice.
3. Microservice is now the sole Authoritative Source of Truth (SSOT).

### Phase 4: Monolith Deprecation & Schema Cleanup
1. Following 14 days of error-free production telemetry, disable monolith in-process notification dispatching.
2. In a scheduled maintenance window, drop `PUBLIC.NOTIFICATIONS` and `PUBLIC.NOTIFICATION_PREFERENCES` from the monolithic database.

---

## 3. Rollback & Disaster Recovery Runbook

If data corruption, message loss, or latency spikes occur during Phase 3:
1. **Instant Gateway Reversion (Under 5s):**  
   Set `gateway.cutover-notification: false` via Spring Actuator `/actuator/env`. Edge Gateway immediately routes all user traffic back to the monolith.
2. **Data Preservation Guarantee:**  
   Because the microservice operates in an independent database schema (`notification_db`), reverting traffic to the monolith does not risk database corruption or transaction lockups in the monolith.
