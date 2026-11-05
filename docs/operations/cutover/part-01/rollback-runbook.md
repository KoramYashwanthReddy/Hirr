# MODULE 57: PRODUCTION ROLLBACK & RECOVERY RUNBOOK

**Document ID:** HIRR-M57-ROLLBACK-001  
**Project:** HirrApp Enterprise Recruitment Platform  
**Purpose:** Reversion of Application, Routing, and Data State Following Cutover Failure  
**Status:** **OPERATIONAL PROCEDURE SPECIFICATION**  

---

## 1. Rollback Decision Framework

A rollback is initiated when a candidate service fails to meet release SLAs, introduces security vulnerabilities, or causes data inconsistency.

```mermaid
flowchart TD
    FAIL["Failure Detected (Error Rate / Latency / Data Inconsistency)"] --> DECIDE{"Can issue be resolved via Config/Flag in < 5 mins?"}
    DECIDE -- Yes --> HOTFIX["Apply Runtime Config Fix / Reduce Canary %"]
    DECIDE -- No --> ROLLBACK["TRIGGER FULL ROLLBACK"]
    ROLLBACK --> STOP_TRAFFIC["Step 1: Shift 100% Traffic Back to Monolith (30s)"]
    STOP_TRAFFIC --> DATA_RECON["Step 2: Reconcile Data Written During Window"]
    DATA_RECON --> VERIFY_HEALTH["Step 3: Verify Monolith Health & Tenant Isolation"]
    VERIFY_HEALTH --> POST_MORTEM["Step 4: Lock Deployment Pipeline & Convene Review"]
```

---

## 2. Immediate Traffic Rollback (Step 1)

* **Objective:** Remove user traffic from the failing candidate service instantly.
* **Execution Command:**
  ```bash
  # Execute emergency rollback in Gateway
  curl -X POST http://gateway.internal:8080/admin/cutover/emergency-rollback \
    -H "Authorization: Bearer $EMERGENCY_TOKEN" \
    -d '{"serviceName": "TARGET_SERVICE", "reason": "Production Release Failure"}'
  ```
* **Verification:**
  Check gateway routing table to ensure 100% of routes point to `careertrack-backend`:
  ```bash
  curl -s http://gateway.internal:8080/actuator/gateway/routes | jq '.[] | {id: .route_id, uri: .uri}'
  ```

---

## 3. Data Rollback & Reconciliation Strategy (Step 2)

Reverting traffic to the monolith leaves a critical problem: **What happens to data created or modified in the microservice while traffic was active?**

### Staged Data Reconciliation:
1. **Idempotent Replay via Outbox:** Microservices must emit change events to Kafka (`*.domain.mutated.v1`). The monolith's synchronization consumer reads these events to backfill state into the monolith database.
2. **Reverse Reconciliation Check:**
   Run the reconciliation engine to detect newly orphaned records:
   ```java
   ReconciliationResult result = governanceEngine.verifyDataReconciliation(
       "hyrrapp-service",
       monolithChecksumMap,
       serviceChecksumMap
   );
   ```
3. **Handling Non-Reversible Business Operations:**
   * *Payment Transactions:* If payments were processed in `hyrrapp-billing-service`, DO NOT reverse or refund automatically. Synchronize subscription entitlements to the monolith database via Stripe subscription ID.
   * *Candidate Applications:* Re-insert submitted applications into the monolith `job_applications` table using application UUIDs.

---

## 4. Configuration & State Restoration (Step 3)

1. **Feature Flags:** Reset all candidate routing flags to `OFF` in the governance configuration.
2. **Secrets & Integration Keys:** Verify that Stripe webhook endpoints point back to the monolith URL (`https://api.hyrrapp.com/api/v1/billing/webhook`).
3. **Database Locks & Connections:** Verify all microservice database connections are terminated to prevent competing background lock acquisition.

---

## 5. Post-Rollback Validation Checklist

Before releasing the incident, verify:
* [ ] Monolith error rate < 0.05%
* [ ] Monolith p95 latency < 150ms
* [ ] Tenant isolation verified across Candidate and Recruiter portals
* [ ] All user authentication flows operational (JWT refresh and login)
* [ ] Background asynchronous jobs (scheduler, resume parsing) executing without errors
* [ ] Zero orphaned transactional outbox messages

---

## 6. Escalation Matrix

| Role | Contact | Responsibility |
| :--- | :--- | :--- |
| **Incident Commander** | `@release-lead` | Overall incident declaration and closure |
| **Database Lead** | `@db-reliability` | Schema lock release, point-in-time restore |
| **Gateway Engineer** | `@edge-routing` | Gateway route table enforcement |
| **Security Officer** | `@appsec-lead` | Verification of no credential or tenant leak |
