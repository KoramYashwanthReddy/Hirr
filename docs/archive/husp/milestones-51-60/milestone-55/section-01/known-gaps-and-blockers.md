# Module 55 — Known Gaps, Blockers, and Residual Reliability Risks

## 1. Known Operational Gaps

1. **Unapproved Production SLOs**:
   - The SLO targets documented herein ($\ge 99.5\%$ availability, p95 $\le 250\text{ ms}$, freshness $\le 5\text{ s}$) are **PROPOSED** engineering baselines. Formal product and executive approval must be completed before communicating these as formal SLAs to customers.
2. **Missing External Alert Routing (PagerDuty/Opsgenie)**:
   - While Spring Boot Actuator and Micrometer emit alertable metrics, an external alert routing system (e.g. Prometheus Alertmanager integrated with PagerDuty) is not currently connected in the development/local environment.
   - *Status*: Environmentally missing in non-production; runbooks rely on automated controller evaluation or manual triage.
3. **Absence of Distributed Tracing Collector (Jaeger/Tempo)**:
   - W3C trace context headers (`traceparent`) are propagated through `W3CTraceContext`, but no centralized distributed tracing daemon is listening.
   - *Mitigation*: Trace IDs are logged in structured SLF4J logs for manual log correlation.
4. **PostgreSQL Connection Pooler Requirement**:
   - As documented in Module 54, scaling beyond 10 pods requires an external pooler (PgBouncer) to prevent database connection exhaustion during scale-out incident response.

---

## 2. Blockers and Environmental Limitations
- **Live Production Multi-Region Redundancy**: HirrApp currently runs in a single region; full multi-region active-active disaster recovery remains an enterprise roadmap item beyond the scope of HUSP.
- **Production Incident Verification**: Simulated incidents in this module were executed strictly in hermetic integration test environments (`SearchReliabilityAndIncidentManagementTest`). No destructive chaos tests were executed against production databases.

