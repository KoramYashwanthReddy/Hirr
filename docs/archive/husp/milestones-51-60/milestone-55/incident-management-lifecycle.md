# Module 55 — Incident Management Lifecycle

## 1. Lifecycle Phases

```mermaid
stateDiagram-v2
    [*] --> DETECTED: Alert Trigger / Anomaly Detection
    DETECTED --> ACKNOWLEDGED: On-call SRE Acknowledges
    ACKNOWLEDGED --> INVESTIGATING: Initial Triage & Hypotheses
    INVESTIGATING --> MITIGATING: Safe Mitigation / Circuit Breaking / Rollback
    MITIGATING --> RESOLVED: Telemetry Confirms Nominal Operation
    RESOLVED --> POST_MORTEM_REQUIRED: SEV-1 or SEV-2 Incident
    RESOLVED --> CLOSED: SEV-3 or SEV-4 Routine Closure
    POST_MORTEM_REQUIRED --> CLOSED: Post-Mortem Published & Action Items Tracked
    CLOSED --> [*]
```

---

## 2. Phase-by-Phase Operational Responsibilities

### 1. Detection
- **Mechanism**: Automated Prometheus alert rule, `SearchReliabilityService.evaluateAnomalies()`, or customer escalation.
- **Artifact**: Automated or manual generation of `SearchIncidentRecord`.

### 2. Acknowledgement
- **Action**: On-call engineer acknowledges the page within the SLA window (15 min for SEV-1, 30 min for SEV-2).
- **Status Change**: Transitions incident state to `ACKNOWLEDGED`.

### 3. Classification & Declaration
- **Action**: Assess blast radius, affected tenants, and user impact to determine severity level (SEV-1 to SEV-4).
- **Communication**: Post initial notification in `#incident-search-war-room`.

### 4. Investigation & Impact Assessment
- **Action**: Formulate testable root-cause hypotheses based on telemetry, logs, and dependency health.
- **Rule**: Avoid uncontrolled trial-and-error changes against live systems.

### 5. Mitigation
- **Action**: Execute non-destructive, verified mitigation steps from the Incident Runbook:
  - Shed non-essential traffic via `SearchCapacityGovernor`.
  - Trip circuit breakers to protect upstream databases.
  - Fail over to secondary OpenSearch node or cache tier.
  - Roll back recent deployment if correlated with a new release.

### 6. Recovery & Validation
- **Action**: Confirm telemetry has returned to normal:
  - Error rate $< 0.1\%$.
  - p95 latency $\le 250\text{ ms}$.
  - Freshness lag $\le 5\text{ seconds}$.
- **Validation**: Execute synthetic test queries across all search domains and verify tenant isolation.

### 7. Resolution
- **Action**: Formally mark incident as `RESOLVED`.
- **Artifact**: Call `SearchReliabilityAdminController.resolveIncident(...)` recording confirmed root cause and resolution summary.

### 8. Post-Mortem & Follow-up
- **Action**: For all SEV-1 and SEV-2 incidents, author a blameless post-mortem document within 48 hours.

