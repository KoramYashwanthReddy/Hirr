# Microservices Rollback & Recovery Runbook
## Standard Operating Procedures for Emergency Traffic Reversion, Data Reconciliation, and Post-Cutover Incident Recovery

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** ROLLBACK-RUNBOOK-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Architecture Approved  
**Execution Authority:** SRE Incident Commander & Principal Software Architect  

---

## 1. Objective Rollback Triggers & Automated Thresholds

A rollback is initiated immediately when any of the following quantitative thresholds is breached during a shadow, canary, or cutover phase:

| Metric / Health Indicator | Telemetry Source | Rollback Trigger Threshold | Evaluation Window | Action Severity |
|---|---|---|---|---|
| **HTTP 5xx Server Error Rate** | Gateway Prometheus metrics | $\text{Error Rate} > 1.0\%$ of requests | 3 consecutive minutes | **IMMEDIATE ROLLBACK** |
| **HTTP 401/403 Security Errors** | Gateway Auth logs | Security failure spike $> 0.5\%$ | 2 consecutive minutes | **IMMEDIATE ROLLBACK** |
| **P99 Request Latency** | OpenTelemetry / APM | $\text{P99} > 1200\text{ms}$ or $2\times$ Monolith baseline | 5 consecutive minutes | **IMMEDIATE ROLLBACK** |
| **Data Reconciliation Divergence** | Continuous reconciliation job | $\text{Discrepancies} > 0$ rows detected | Instantaneous trigger | **FREEZE & ROLLBACK** |
| **Kafka Event Lag Spike** | Kafka consumer metrics | Lag $> 10,000$ messages or DLQ spike | 5 consecutive minutes | **CANARY REVERT** |
| **Circuit Breaker Open State** | Resilience4j actuator | Circuit breaker open $\ge 60$ seconds | Continuous probe | **CIRCUIT FALLBACK** |

---

## 2. Master Rollback Decision & Action Matrix

| Failure Scenario | Detection Signal | Immediate Containment Action | Traffic Reversion Step | Data Recovery & Sync | Post-Rollback Verification |
|---|---|---|---|---|---|
| **Microservice Crash / Outage** | Kubernetes CrashLoopBackOff; Gateway 503 errors | Gateway circuit breaker trips; stop canary traffic | Revert gateway route `target = local` (monolith) | Check in-flight transactions; re-enable monolith writer | Monolith health probe returns `UP`; errors drop to 0% |
| **Contract Incompatibility** | Unparseable JSON; 400 Bad Request spike | Freeze canary percentage at 0% | Route all traffic to monolithic endpoint | Assess accepted requests; rollback invalid schema | Verify client UI renders without JavaScript console errors |
| **Data Divergence / Mismatch** | Reconciliation checksum failure | Freeze write operations on microservice | Divert writes back to monolith authoritative table | Reconcile divergent rows using reverse backfill script | Run full table checksum comparison; assert 100% parity |
| **Authorization Regression** | 403 Forbidden on valid recruiter actions | Disable newly extracted auth route | Route to monolith `SecurityConfig` gate | Audit security log for unauthorized data access | Recruiter dashboard loads with verified role access |
| **Outbox / Kafka Poison Loop** | Consumer DLQ count increments; processing stalled | Pause consumer group on poisoned topic | Authoritative writes remain in local database | Isolate poison event ID; route to DLQ analysis buffer | Consumer resumes lag drain; DLQ alerts clear |

---

## 3. Step-by-Step Executable Traffic Reversion Runbook

When an incident commander decides to roll back traffic, execute the following four steps in exact sequence:

### Step 1: Emergency Traffic Kill-Switch (Duration: $< 30$ seconds)
In `hyrrapp-gateway`, set the canary percentage to 0% or flip the destination target back to the monolith:
```bash
# Example via Gateway Administrative API (or GitOps PR merge):
curl -X POST "http://gateway.hyrrapp.internal:8080/api/v1/gateway/routes/{serviceRouteId}/revert" \
  -H "X-Internal-Service-Key: ${INTERNAL_SERVICE_KEY}" \
  -H "Content-Type: application/json" \
  -d '{"target": "local", "canaryPercentage": 0}'
```
* **Verification:** Check gateway metrics: traffic to the extracted microservice drops to zero instantly; 100% of requests route to monolith kernel.

### Step 2: Stop Microservice Write Ingress (Duration: $< 1$ minute)
Put the extracted microservice into maintenance/read-only mode to prevent partial updates while reconciliation runs:
```bash
curl -X POST "http://{service}.hyrrapp.internal:8082/actuator/env" \
  -H "Content-Type: application/json" \
  -d '{"name": "service.read-only-mode", "value": "true"}'
```

### Step 3: Assess Data Divergence & Execute Reverse Sync (Duration: Variable)
If the microservice processed writes during the canary phase before the rollback:
1. Query the microservice's `outbox_events` table for all events committed during the canary window:
   ```sql
   SELECT id, aggregate_id, event_type, payload, created_at 
   FROM outbox_events 
   WHERE created_at >= :canaryStartTime 
   ORDER BY created_at ASC;
   ```
2. Replay these events through the reverse reconciliation consumer to apply updates to the monolith's tables, preserving single-writer consistency.

### Step 4: Validate Monolith Health & Reopen Services
1. Run smoke tests on the affected domain (e.g., submit test job application, perform login).
2. Confirm error rates, latencies, and database connection pools in the monolith return to nominal baseline.

---

## 4. The Point-of-No-Return & Irreversible Operations

### 4.1 Reversible vs Irreversible Operations
Not all operations can be undone by switching gateway traffic:
* **Reversible Operations:** Job postings saved as drafts, candidate profile updates, user preference toggles, read queries.
* **Irreversible Operations:**
  1. **Stripe Payment Captures:** Financial transactions charged to customer credit cards cannot be un-charged without issuing refunds.
  2. **External Email / SMS Dispatches:** Candidate interview invitation emails sent via SendGrid/Twilio cannot be un-sent.
  3. **Signed Legal Offers:** Candidate job offers digitally signed cannot be silently revoked.

### 4.2 The Point-of-No-Return Policy
> **Forward-Recovery Invariant:**
> Once an extracted service has accepted and committed irreversible business operations (such as billing invoice charges or signed employment contracts), **traditional rollback is prohibited**. 
> The platform must execute **Fix-Forward Recovery** under architectural supervision, applying compensating transactions (e.g. issuing billing credits) rather than tearing down the service database.

---

## 5. Post-Rollback Protocol & Root-Cause Post-Mortem

1. **Incident Triage:** The transition state moves to `ROLLED_BACK`.
2. **Post-Mortem Window:** A mandatory blameless root-cause analysis (RCA) meeting must be conducted within 48 hours.
3. **Re-planning Gate:** The service extraction state resets to `DESIGNED`. The engineering team must address the defect, update contract tests in Module 03, and re-certify all 7 Cutover Gates before scheduling another canary deployment.
