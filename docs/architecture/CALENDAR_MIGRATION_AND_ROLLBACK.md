# CALENDAR MIGRATION AND ROLLBACK STRATEGY

**Module:** 31 of 50 — Calendar Integration & Working Hours Sync  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. Migration Overview

Module 31 transitions calendar and availability capabilities into single-writer domain ownership.
Existing records in `calendar_connections` and `user_working_hours` are fully preserved with backward-compatible schema extensions (`version`, `is_overnight`, `last_sync_attempt_at`, `last_sync_error_category`, `granted_scopes`).

The new `availability_slots` table stores materialized free/busy intervals and manual overrides without impacting existing interview schedules.

---

## 2. Cutover & Coexistence Rules

1. **No Simultaneous Writers:** The modular monolith remains the authoritative writer during Phase G until the Interview & Scheduling microservice is fully extracted.
2. **Zero Breaking Schema Changes:** All added columns have default values or are nullable, ensuring zero downtime for running instances.
3. **Reversible Gateway Cutover:** API Gateway (`hyrrapp-gateway`) routes `/api/v1/availability/**` and `/api/v1/calendar/**` to the designated service handler with immediate rollback capability via feature flags.

---

## 3. Rollback Procedure

If a regression or provider incompatibility is detected:
1. Revert Gateway route target in `GatewayRouteRegistry.java` to monolith fallback.
2. The newly added columns (`is_overnight`, `version`, `availability_slots`) are non-destructive and do not require database drop or rollback scripts.
3. Invalidate Redis availability cache keys matching `calendar:availability:*` to clear any computed slot state.\n