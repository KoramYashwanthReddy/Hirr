# MODULE 57: PRODUCTION CUTOVER OPERATIONAL RUNBOOK

**Document ID:** HIRR-M57-RUNBOOK-001  
**Project:** HirrApp Enterprise Recruitment Platform  
**Target:** Phased Service Cutover  
**Status:** **PROPOSED — NOT APPROVED FOR REAL PRODUCTION EXECUTION**  
*(Requires explicit written authorization from Change Advisory Board prior to execution)*

---

## 1. Roles and Responsibilities

During an authorized production cutover window, the following personnel must be on active duty:
* **Incident & Release Commander:** Owns go/no-go decisions, cutover timing, and communication.
* **Lead SRE / DevOps Engineer:** Executes traffic routing adjustments, watches infrastructure metrics, and initiates emergency rollback if commanded.
* **Domain Lead Architect:** Validates domain invariants, data consistency, and API contracts.
* **Security & Compliance Officer:** Monitors tenant isolation, auth failures, and audit logs.

---

## 2. Cutover Preconditions & Readiness Verification

Before initiating any traffic shifting, the Release Commander must verify:
1. [ ] **Release Gate Status:** Target service assessment in `CutoverGovernanceEngine` has received an explicit `GO` or `CONDITIONAL_GO` verdict.
2. [ ] **Human Release Approval:** Signed digital authorization recorded in the cutover approval log.
3. [ ] **Database Integrity:** No pending or broken migrations; schema verified on non-5432 disposable staging instance.
4. [ ] **Backup Verification:** Cold backup and WAL archiving verified within the last 60 minutes (`module-53`).
5. [ ] **Telemetry Active:** Prometheus alerts, Grafana dashboards, and Datadog/ELK trace ingestion healthy (`module-54`).
6. [ ] **Rollback Automation Ready:** `TrafficRoutingManager.emergencyRollbackToMonolith` primed and tested.

---

## 3. Step-by-Step Traffic Shifting Procedure

### Step 3.1: Pre-Cutover Health Check (T-30 Minutes)
Execute health and readiness probes against both the monolith and the target candidate service:
```bash
# 1. Monolith Readiness
curl -s -f http://monolith.internal:8080/actuator/health | jq .

# 2. Candidate Microservice Readiness
curl -s -f http://candidate-service.internal:8081/actuator/health | jq .

# 3. Verify Database Safety (Ensure no target uses port 5432)
```

### Step 3.2: Canary Pilot (5% Traffic) — T-0
* **Action:** Shift 5% of external tenant traffic to candidate service using deterministic sticky routing.
* **Mechanism:**
  ```java
  // Executed via Admin Cutover Endpoint or Gateway Config
  routingManager.adjustTraffic(assessment, 5, "ReleaseCommander", "Phase 1: 5% Canary Pilot");
  ```
* **Observation Window:** 30 minutes.
* **Acceptance Criteria:**
  - HTTP 5xx error rate < 0.1%
  - p99 response latency < 250ms
  - Zero authentication or tenant-leakage security alerts
  - Checksum reconciliation delta = 0

### Step 3.3: Expanded Pilot (25% Traffic) — T+30 Minutes
* **Action:** Shift traffic to 25%.
* **Observation Window:** 60 minutes.
* **Acceptance Criteria:**
  - Database connection pool utilization < 60%
  - Kafka consumer lag < 100 messages
  - Memory and CPU utilization stable < 70%

### Step 3.4: Majority Traffic (50% Traffic) — T+90 Minutes
* **Action:** Shift traffic to 50%.
* **Observation Window:** 120 minutes.
* **Acceptance Criteria:**
  - Financial/Billing reconciliation confirms zero duplicate transactions.
  - Job posting and application counts match monolith data store.

### Step 3.5: Full Cutover (100% Traffic) — T+210 Minutes
* **Action:** Shift 100% of route traffic to candidate microservice.
* **Action:** Keep monolith endpoints running in standby mode for 7 days (grace period).
* **Notification:** Notify all stakeholders via `#hirrapp-release-announcements`.

---

## 4. Abort Criteria & Automatic Stop Conditions

The cutover MUST be aborted immediately, and traffic reverted 100% to the modular monolith, if ANY of the following occur:
1. **Error Rate Spike:** HTTP 5xx error rate exceeds 1.0% over a 3-minute rolling window.
2. **Latency Regression:** p95 latency exceeds 500ms or p99 exceeds 1500ms.
3. **Security Invariant Violation:** Any cross-tenant data access, unauthorized role escalation, or missing audit event.
4. **Data Desynchronization:** Reconciliation check detects conflicting state or data corruption.
5. **Database Saturation:** Connection pool exhaustion or deadlocks observed.
6. **Unhandled Exception:** Uncaught critical exception cascading through dependent services.

---

## 5. Emergency Abort Command

If an abort trigger is reached, execute immediately:
```bash
# Emergency rollback API call via Gateway Admin CLI
curl -X POST http://gateway.internal:8080/admin/cutover/emergency-rollback \
  -H "Authorization: Bearer $EMERGENCY_RELEASE_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"serviceName": "hyrrapp-identity-service", "reason": "Sustained 5xx error spike (2.8%)"}'
```
Or in Java runtime:
```java
routingManager.emergencyRollbackToMonolith("hyrrapp-identity-service", "ReleaseCommander", "5xx spike threshold breached");
```
*Expected Result:* Traffic returns to 100% Monolith within 30 seconds.
