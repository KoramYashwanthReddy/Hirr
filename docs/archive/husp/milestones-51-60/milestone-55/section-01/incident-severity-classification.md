# Module 55 — Incident Severity Classification Model

## 1. Classification Hierarchy
Incidents within HUSP are classified into four distinct severity tiers based on user impact, data integrity, and security exposure:

```mermaid
graph TD
    SEV1["SEV-1: Critical Outage / Security Breach<br>(Ack: 15 min | Update: 30 min | War Room Active)"]
    SEV2["SEV-2: Major Domain Degradation<br>(Ack: 30 min | Update: 1 hour | Primary Triage)"]
    SEV3["SEV-3: Partial Functional Degradation<br>(Ack: 2 hours | Update: Daily | Standard Queue)"]
    SEV4["SEV-4: Minor Operational Anomaly<br>(Ack: 1 business day | Standard Sprint Backlog)"]

    SEV1 --> SEV2
    SEV2 --> SEV3
    SEV3 --> SEV4
```

---

## 2. Severity Matrix

### SEV-1 — Critical (Platform Outage / Breach)
* **Definition**: Complete unavailability of search capabilities across all domains, verified cross-tenant data bleed, unauthorized candidate personal data exposure, or catastrophic index data loss.
* **Examples**:
  - OpenSearch cluster completely dead and database projection fallbacks exhausted.
  - Recruiter in Company A receives candidate notes or salary criteria belonging to Company B.
  - Critical authentication bypass on search endpoints.
* **Target Acknowledgement**: $\le 15\text{ minutes}$.
* **Target Mitigation**: $\le 1\text{ hour}$.
* **Escalation**: Immediate paging of Principal SRE, VP of Engineering, and Security Incident Lead; mandatory post-mortem.

---

### SEV-2 — High (Major Domain Degradation)
* **Definition**: High error rate ($> 5\%$) on core search domains (`job` or `candidate`), persistent Kafka ingestion pipeline stoppage exceeding 1 hour, or open circuit breakers on primary search routes.
* **Examples**:
  - OpenSearch node garbage collection pause causing 50% of search queries to time out.
  - Ingestion worker crash loop causing newly published jobs to not appear in search.
* **Target Acknowledgement**: $\le 30\text{ minutes}$.
* **Target Mitigation**: $\le 4\text{ hours}$.
* **Escalation**: Secondary on-call engineer, Engineering Manager; post-mortem required.

---

### SEV-3 — Medium (Limited Degradation)
* **Definition**: Non-critical functional degradation with viable operational fallbacks.
* **Examples**:
  - Redis cache down, system running on Caffeine L1 with elevated response times ($120\text{ ms}$ vs $40\text{ ms}$).
  - Autocomplete typeahead failing while main search works cleanly.
* **Target Acknowledgement**: $\le 2\text{ hours}$.
* **Target Mitigation**: $\le 24\text{ hours}$.

---

### SEV-4 — Low (Operational Anomaly)
* **Definition**: Minor telemetry anomalies, isolated retry exhaustions, or non-impacting warnings.
* **Target Acknowledgement**: Next business day.
* **Target Mitigation**: Next regular sprint release.

