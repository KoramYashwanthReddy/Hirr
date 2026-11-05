# COMPANY & WORKSPACE SERVICE CUTOVER & ROLLBACK RUNBOOK

**Target Service:** `hyrrapp-company-service` (Port 8086)  
**Fallback Service:** Modular Monolith Core (Port 8080 internal)  
**Control Mechanism:** Dynamic Gateway Cutover Property `hyrrapp.gateway.cutover-company`  

---

## 1. Zero-Downtime Reversible Cutover Architecture

The API Gateway (`hyrrapp-gateway`) maintains dynamic routing logic in `GatewayRouteRegistry`:

```java
if (gatewayProperties.isCutoverCompany()) {
    // Traffic routes to standalone Company Service on Port 8086
    routeRegistry.put("/api/company", "company");
    routeRegistry.put("/api/v1/company", "company");
    routeRegistry.put("/api/v1/workspaces", "company");
} else {
    // Traffic routes to monolith core
    routeRegistry.put("/api/company", "core");
    routeRegistry.put("/api/v1/company", "core");
    routeRegistry.put("/api/v1/workspaces", "core");
}
```

This guarantees **immediate, bidirectional switching** between the extracted microservice and the legacy monolith kernel without requiring server restarts.

---

## 2. 10-Stage Production Cutover Execution Plan

```mermaid
sequenceDiagram
    autonumber
    participant Ops as Platform Engineer
    participant DB as Isolated DB Replica
    participant Svc as Company Service :8086
    participant GW as API Gateway :8080
    participant Client as Web/Mobile Client

    Ops->>DB: 1. Run Data Reconciliation Script
    Ops->>Svc: 2. Start Company Service in Staging
    Ops->>Svc: 3. Verify Health Probes (/actuator/health)
    Ops->>GW: 4. Enable Dark Traffic / Shadow Mode
    Ops->>GW: 5. Verify Shadow Logs & Latency (<50ms)
    Ops->>GW: 6. Set cutover-company: true (Canary 10%)
    Client->>GW: 7. Client Requests Route to :8086
    Ops->>GW: 8. Increase to 100% Traffic
    Ops->>Svc: 9. 24-Hour Soak & Telemetry Audit
    Ops->>Ops: 10. Finalize Cutover Certification
```

### Stage Details
1. **Reconciliation Pre-check:** Verify no orphaned company members or broken domain uniqueness constraints on target database.
2. **Health Verification:** Confirm readiness probe returns `UP` on `http://localhost:8086/actuator/health`.
3. **Internal Key Validation:** Verify Gateway and downstream services possess matching `X-Internal-Service-Key`.
4. **Traffic Cutover:** Update `hyrrapp.gateway.cutover-company: true` in configuration repository.
5. **Post-Cutover Soak:** Monitor error rates, latency (p99 < 150ms), and audit log generation.

---

## 3. Emergency Rollback Runbook

### 3.1 Rollback Trigger Conditions
Initiate rollback immediately if any of the following occur within the 24-hour post-cutover window:
- Error rate on `/api/company/**` or `/api/v1/workspaces/**` exceeds **0.5%** for >3 consecutive minutes.
- P99 latency on company endpoints exceeds **500ms**.
- Downstream Job Service experiences repeated S2S validation timeouts (>3 circuit breaker trips).
- Data divergence detected between company members and active users.

### 3.2 Rollback Execution Steps
1. **Toggle Gateway Cutover Flag:**
   Update `services/hyrrapp-gateway/src/main/resources/application.yaml`:
   ```yaml
   hyrrapp:
     gateway:
       cutover-company: false
   ```
2. **Reload Gateway Configuration:**
   Send POST to Gateway actuator refresh: `POST http://localhost:8080/actuator/refresh` or trigger config reload.
3. **Verify Route Restoration:**
   Confirm Gateway immediately forwards `/api/company/**` requests to the monolith kernel (`core`).
4. **Data Sync & Reconciliation:**
   Replay any company creation or update events that occurred during the microservice window into the monolith tables.
5. **Post-Mortem Investigation:**
   Analyze `hyrrapp-company-service` application logs and distributed traces to identify root cause prior to re-attempting cutover.
