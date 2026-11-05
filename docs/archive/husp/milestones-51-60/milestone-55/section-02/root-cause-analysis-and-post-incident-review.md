# Module 55 — Root-Cause Analysis and Post-Incident Review

## 1. Principles of Blameless Post-Mortem Reviews
In enterprise engineering culture:
- **Blamelessness**: Human error is a symptom of systemic failure, not the root cause. Assume engineers acted with good intentions given the information they had.
- **Evidence-Based Grounding**: Every timeline event and root-cause conclusion must be substantiated by timestamps, log excerpts, metric charts, or code traces.
- **Action-Oriented Remediation**: Post-mortems must yield concrete, trackable engineering Jira/linear tickets with assigned owners and deadlines.

---

## 2. Standardized Post-Incident Review Template

```markdown
# Incident Post-Mortem: [INC-ID] — [Incident Title]

## 1. Summary
* **Date**: YYYY-MM-DD
* **Severity**: [SEV-1 / SEV-2]
* **Incident Commander / Lead**: [Role / Name]
* **Impact Duration**: [X hours Y minutes]
* **User Impact**: [Number of failed searches, affected companies, customer impact]

## 2. Impact on SLOs & Error Budget
* **SLO Breached**: [e.g. Availability, Latency p95, Index Freshness]
* **Error Budget Consumed**: [e.g. 14.5% of monthly budget]
* **Peak Burn Rate**: [e.g. 12.0x]

## 3. Incident Timeline (UTC)
* `HH:MM` — Anomaly detected by alert rule [AlertName].
* `HH:MM` — Incident declared by [Lead] as SEV-X.
* `HH:MM` — Initial mitigation attempted: [Action].
* `HH:MM` — Effective mitigation applied: [Action].
* `HH:MM` — Telemetry confirmed recovery; incident resolved.

## 4. Root Cause & Contributing Factors
* **Primary Root Cause**: [Detailed technical explanation of the failure mechanism].
* **Contributing Factors**:
  - Architectural dependencies.
  - Configuration or environment limits.
  - Telemetry blind spots.

## 5. What Went Well
* [Positive response items, effective runbooks, fast rollback].

## 6. What Went Poorly
* [Slow detection, noisy alerts, ambiguous runbook steps].

## 7. Where We Got Lucky
* [Serendipitous mitigation, off-peak timing].

## 8. Corrective & Preventative Action Items
| Action Item | Type | Owner | Target Date | Ticket Ref |
|---|---|---|---|---|
| Increase OpenSearch heap to 8GB | Preventative | Infra Team | 2026-11-15 | HUSP-1042 |
| Add metric for circuit breaker half-open state | Observability | SRE Team | 2026-11-10 | HUSP-1043 |
| Refine alert threshold from 5m to 2m | Detection | SRE Team | 2026-11-08 | HUSP-1044 |
```

