# Notification Emergency Controls & Operational Runbook

## 1. Overview & Objective

This runbook establishes standard operating procedures (SOPs) for site reliability engineers (SREs), incident commanders, and notification platform leads during critical platform outages, third-party provider degradations, downstream webhook target failures, or security incidents involving notification channels.

---

## 2. Emergency Kill Switch Architecture

The `OPERATIONAL_KILL_SWITCH` mechanism enables sub-second suppression of entire communication channels without deploying code, restarting pods, or modifying application properties.

### Key Characteristics:
1. **Supreme Precedence**: Once activated (`emergencyDisabled = true`), the flag immediately returns `enabled = false` with reason `EMERGENCY_KILL_SWITCH_ACTIVE`.
2. **Override Invalidation**: Bypasses and overrides all tenant-specific overrides and percentage cohort evaluations.
3. **In-Memory Cache Invalidation**: All cluster nodes discard cached evaluation states within milliseconds of the database update.
4. **Non-Destructive Suppression**: Notifications requesting the disabled channel are either gracefully diverted to safe fallback channels (e.g., In-App Inbox) or safely deferred/suppressed with explicit reason codes (`CHANNEL_NOT_OPERATIONAL`).

---

## 3. Incident Response Procedures

### Scenario A: Outbound Webhook Broker Degradation / High Failure Rate
**Symptom**: Webhook worker queues ballooning, remote endpoints timing out, thread pool exhaustion.
**Action**:
1. Execute Emergency Kill Switch via Admin API:
   ```bash
   POST /api/admin/feature-flags/notification.channel.webhook.enabled/emergency-disable
   Authorization: Bearer <ADMIN_OR_SUPERADMIN_JWT>
   Content-Type: application/json

   {
     "reason": "Incident INC-8492: Downstream webhook worker queue saturation",
     "notifyTeam": true
   }
   ```
2. Verify that delivery attempts halt immediately:
   - Check Prometheus metric: `hyrrapp_feature_flag_evaluations_total{flag="notification.channel.webhook.enabled",result="disabled",reason="EMERGENCY_KILL_SWITCH_ACTIVE"}`.
3. Drain stuck queues or investigate remote connectivity.
4. Once downstream infrastructure is stabilized, restore channel:
   ```bash
   POST /api/admin/feature-flags/notification.channel.webhook.enabled/restore
   Authorization: Bearer <ADMIN_OR_SUPERADMIN_JWT>
   Content-Type: application/json

   {
     "reason": "Incident INC-8492: Webhook queues normalized and capacity restored"
   }
   ```

---

### Scenario B: Mailgun / SendGrid Outage or Bounce Rate Spike
**Symptom**: Email provider returning HTTP 5xx or bounce rate exceeding 5%.
**Action**:
1. Disable Email Delivery Channel:
   ```bash
   POST /api/admin/feature-flags/notification.channel.email.enabled/emergency-disable
   ```
2. Notification Decision Engine automatically diverts high-priority notifications to `IN_APP` inbox or defers non-urgent communications.
3. Switch upstream provider or wait for upstream incident resolution.
4. Restore email channel upon provider recovery.

---

## 4. Audit & Post-Mortem Obligations

Every emergency activation records an immutable audit record in `notification_feature_flag_audits`:
- Incident ticket reference in `reason`.
- Operator identity in `changed_by`.
- Timestamp and previous state snapshot.

