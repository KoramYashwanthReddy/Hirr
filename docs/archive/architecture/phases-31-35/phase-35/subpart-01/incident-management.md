# Module 35 — Incident Management & Lifecycle Architecture

## 1. Overview
Module 35 delivers the enterprise incident response engine for HirrApp. It bridges real-time observability telemetry from Module 34 with structured human-in-the-loop triage, containment, resolution, and post-incident review.

---

## 2. Severity Classification & Response SLAs

| Severity | Definition | MTTA Target | Update Cadence | Escalation Protocol |
|---|---|---|---|---|
| **`SEV_1_CRITICAL`** | Total service outage, critical data corruption, catastrophic database saturation. | &lt; 5 minutes | Every 15 minutes | Executive notification, incident commander assigned, all hands on deck. |
| **`SEV_2_HIGH`** | Degraded performance (P95 latency &gt; 1s), partial service disruption, rate-limit cascades. | &lt; 15 minutes | Every 30 minutes | Core engineering lead notified, standby SRE engaged. |
| **`SEV_3_MODERATE`** | Isolated tenant issue, background job lag, non-critical webhook failures. | &lt; 1 hour | Hourly | On-call engineer during business hours. |
| **`SEV_4_LOW`** | Cosmetic UI bug, minor telemetry anomaly, low-impact documentation discrepancy. | &lt; 24 hours | Daily / As needed | Standard sprint backlog triage. |

---

## 3. Incident State Machine

```mermaid
stateDiagram-v2
    [*] --> OPEN: Incident Declared
    OPEN --> ACKNOWLEDGED: On-call Acknowledges
    ACKNOWLEDGED --> INVESTIGATING: Triage & RCA Begun
    INVESTIGATING --> MITIGATED: Traffic Stabilized / Workaround
    MITIGATED --> RESOLVED: Root Cause Addressed
    RESOLVED --> CLOSED: Post-Mortem & Action Items Filed
    CLOSED --> [*]
```

### Transition Validation Rules:
- Direct jump from `OPEN` to `RESOLVED` or `CLOSED` is rejected (`IllegalStateException`).
- Moving to `RESOLVED` requires a non-blank resolution summary.
- Every state transition automatically records a timestamped entry into `admin_incident_timeline`.

