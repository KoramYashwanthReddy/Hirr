# Module 33 — Operational Incident & Emergency Playbooks

## 1. Scenario A: Global Notification Flood / Outage
### Trigger
External downstream alerting reports that users are receiving high volumes of notifications or the notification queue is overflowing.

### Step-by-Step Response Playbook
1. **Engage Global Kill Switch:**
   - Super Admin opens Super Admin Console: `/app/superadmin/workflow-automation/`.
   - Navigates to **Emergency Controls** tab.
   - Flips **Global Automation Kill Switch** toggle to `ACTIVE`.
   - In the confirmation dialog, enters reason: *"Emergency halt: Downstream broker overload incident #INC-4029"*.
   - Confirms action.
2. **Verification:**
   - Global status banner turns red: `CRITICAL: Global Automation Kill Switch is ACTIVE`.
   - Polling logs confirm: `Global automation kill switch is ACTIVE. Skipping pending event processing.`
   - Queue intake pauses; outbox events remain safely stored in `PENDING` status.
3. **Investigation & Mitigation:**
   - Inspect event logs and rule configurations to identify rogue rule.
   - Pause or retire the specific misconfigured rule.
4. **Resumption:**
   - Click **Disengage Kill Switch** on the emergency banner.
   - Enter resumption reason: *"Incident #INC-4029 mitigated. Resuming event processing."*
   - Normal event polling resumes and processes backlog cleanly.

---

## 2. Scenario B: Third-Party Email Delivery Provider Outage
### Trigger
Email service provider returns HTTP 503 Service Unavailable or rate limit errors.

### Step-by-Step Response Playbook
1. **Disable `SEND_EMAIL` Action Type:**
   - Navigate to `/app/superadmin/workflow-automation/` -> **Emergency Controls** tab.
   - Under **Tier 2: Action-Type Safety Controls**, find `SEND_EMAIL`.
   - Toggle to disabled and provide reason: *"Provider SendGrid 503 incident"*.
2. **Impact & Behavioral Verification:**
   - Non-email automations (`CREATE_NOTIFICATION`, `UPDATE_APPLICATION_STATUS`, etc.) continue operating normally.
   - Rules specifying `SEND_EMAIL` have their executions marked as `BLOCKED`.
   - No retry storm is generated against the failing email provider.
3. **Resumption:**
   - Once provider service is restored, toggle `SEND_EMAIL` back to enabled.
   - Admins can trigger manual retries for blocked executions via `/api/v1/workflows/{id}/executions/{execId}/retry`.

---

## 3. Scenario C: Single Misbehaving Workflow
### Trigger
A single workflow is repeatedly triggering unexpected stage transitions.

### Step-by-Step Response Playbook
1. **Pause Workflow:**
   - In Workflow Directory, locate the workflow and click **Pause** (or use `POST /api/v1/workflows/{id}/pause`).
   - Workflow enters `PAUSED` lifecycle state immediately.
2. **Audit & Edit:**
   - Rule enters editable state.
   - Edit the condition DSL in Rule Builder, test in Dry-Run Sandbox.
   - Saving updates the rule to version `v(N+1)` in `DRAFT` status.
   - Re-submit for approval and publish.

