# Module 55 — Service Level Objectives (SLOs) and Targets

## 1. Overview and Target-Setting Policy
In accordance with Module 55 Section 3 Rule 11:
> **"Distinguish measured values from proposed targets. Do not describe proposed targets as approved. Do not invent production baselines."**

The targets defined below represent engineering-proposed operational objectives based on empirical benchmarks from Modules 46 (Performance), 48 (Reliability), and 54 (Capacity). They are explicitly classified as **PROPOSED** pending formal stakeholder sign-off.

---

## 2. Proposed Search Platform SLO Catalog

| Objective ID | Service / Scope | SLI Metric | Proposed Target | Evaluation Window | Approval Status | Primary Dependency |
|---|---|---|---|---|---|---|
| **SLO-01** | Unified Search API | Availability ($\text{SLI}_{\text{avail}}$) | $\ge 99.5\%$ | 30-day rolling | **PROPOSED** | OpenSearch + PG Auth + Redis |
| **SLO-02** | Search API Latency | Latency p95 ($P_{95}$) | $\le 250\text{ ms}$ | 30-day rolling | **PROPOSED** | OpenSearch Client + Network |
| **SLO-03** | Search API Latency | Latency p99 ($P_{99}$) | $\le 500\text{ ms}$ | 30-day rolling | **PROPOSED** | OpenSearch GC & Disk I/O |
| **SLO-04** | Autosuggest & Typeahead | Latency p95 ($P_{95}$) | $\le 80\text{ ms}$ | 30-day rolling | **PROPOSED** | Caffeine L1 + Redis L2 |
| **SLO-05** | Kafka CDC Ingestion | Ingestion Success ($\text{SLI}_{\text{ingestion}}$) | $\ge 99.0\%$ | 30-day rolling | **PROPOSED** | Kafka Broker + Consumer Worker |
| **SLO-06** | Data Freshness | End-to-End Replication Lag | $\le 5000\text{ ms}$ | 30-day rolling | **PROPOSED** | Outbox Poller + Kafka + OpenSearch |
| **SLO-07** | Search Correctness | Tenant Isolation & Integrity | $\ge 99.99\%$ | 30-day rolling | **PROPOSED** | Security Filter + Scope Validator |

---

## 3. Rationale for Proposed Thresholds

1. **Availability ($\ge 99.5\%$)**:
   - Allows approximately **3.6 hours of downtime / degraded execution per 30 days**.
   - Reflects a single-region deployment with high-availability pod replication (2 pods min) and multi-node OpenSearch.
   - Pushing to $99.9\%$ requires multi-region active-active database replication which HirrApp does not currently operate.

2. **Latency p95 ($\le 250\text{ ms}$)**:
   - Measured baseline under nominal load is $45\text{ ms}$ average response time.
   - $250\text{ ms}$ accommodates high-volume compound queries with multiple filters (e.g., candidate skill matching + faceted aggregations).

3. **Freshness Lag ($\le 5\text{ seconds}$)**:
   - PostgreSQL outbox poller runs every $1000\text{ ms}$.
   - Kafka message transmission and consumer processing takes $50\text{--}200\text{ ms}$.
   - OpenSearch index refresh interval is configured at $1\text{ second}$.
   - $5\text{ seconds}$ represents a comfortable upper bound under peak traffic before search results are considered visibly stale.

