# Notification & Email Gateway Cutover Management & Rollback Runbook

**Document Reference:** `HIRR-NOTIF-MOD-05-CUTOVER`  
**Module Identifier:** `Module 05` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Controlled Traffic Migration, Canary Gating & Zero-Downtime Rollback  
**Author:** Production Reliability Architect & Distributed Systems Engineer  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 05  

---

## 1. Traffic Cutover Strategy

The HirrApp Edge Gateway provides **dynamic configuration-driven traffic cutover** controlled by Spring property `gateway.cutover-notification` (environment variable `GATEWAY_CUTOVER_NOTIFICATION`).

```
[Incoming Public Request: /api/notifications/**]
                       │
                       ▼
            [Edge Gateway Dispatcher]
                       │
          Is cutover-notification == true?
                       │
            ├── NO  ──▶ Route to CORE (Monolith :8081) [SAFE DEFAULT]
            └── YES ──▶ Route to NOTIFICATION (Microservice :8082) [CUTOVER ACTIVE]
```

---

## 2. Activation Prerequisites Checklist (Go / No-Go Gates)

Before setting `GATEWAY_CUTOVER_NOTIFICATION=true` in production:
1. **Gate 1 (Build Autonomy):** `hyrrapp-notification-service.jar` builds autonomously and passes 100% of test suites (Verified in Module 03).
2. **Gate 2 (Database Ownership):** `notification_db` schema is fully provisioned on PostgreSQL port 5432 and Flyway migrations `V1`–`V9` have applied successfully (Verified in Module 04).
3. **Gate 3 (Health Check 200 OK):** Microservice Actuator endpoint `GET http://notification-service:8082/actuator/health` returns status `UP` with database connectivity verified.
4. **Gate 4 (Dual-Write / Outbox Active):** Monolith has been verified writing domain events to the outbox to prevent split-brain visibility.
5. **Gate 5 (Production Secrets):** Live SMTP/SendGrid credentials configured in environment to prevent mock sinkholing.

---

## 3. Explicit Step-by-Step Rollback Runbook

If elevated error rates (5xx > 0.1%), latency spikes (> 500ms), or data anomalies are observed post-cutover:

### Execution Sequence (Mean Time to Rollback < 5 Seconds):
1. **Step 1 — Trigger Gateway Actuator Property Reversion:**
   Execute an authenticated HTTP POST to the Gateway management endpoint:
   ```bash
   curl -X POST "http://localhost:8080/actuator/env" \
     -H "Content-Type: application/json" \
     -H "Authorization: Bearer <SUPER_ADMIN_JWT>" \
     -d '{"name": "gateway.cutover-notification", "value": "false"}'
   
   curl -X POST "http://localhost:8080/actuator/refresh" \
     -H "Authorization: Bearer <SUPER_ADMIN_JWT>"
   ```
2. **Step 2 — Alternative Container Environment Fallback:**
   In Kubernetes or Docker Compose, set:
   ```yaml
   GATEWAY_CUTOVER_NOTIFICATION: "false"
   ```
   and perform a rolling restart (`kubectl rollout restart deployment/hyrrapp-gateway`).
3. **Step 3 — Post-Rollback Verification:**
   Verify that `GET /api/notifications/unread-count` immediately routes to `:8081` (`core`).
4. **Step 4 — Telemetry & Post-Mortem:**
   Inspect Prometheus metrics and OpenTelemetry trace logs for root cause analysis.
