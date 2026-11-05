# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 06 — Evidence-Based Risk Classification Models

---

### 1. Classification Philosophy: Multi-Signal Evidence Weighting

A robust search abuse detection system must avoid brittle binary decisions. Flagging a user simply because they typed a long query or searched five times quickly produces unacceptable false positives that frustrate genuine recruiters.

HUSP employs an **evidence-based risk classification model** where multiple independent behavioral, syntactic, and temporal signals are weighted and aggregated into a deterministic composite risk score (`0` to `100`+).

---

### 2. Multi-Signal Weighting Matrix

| Signal Group | Specific Signal / Indicator | Anomaly Condition | Risk Weight | Evidence Payload Captured |
| :--- | :--- | :--- | :--- | :--- |
| **Syntactic / AST** | AST Tree Depth | Depth > 10 | +35 | `ast_depth: 12`, AST tree dump |
| **Syntactic / AST** | Term Count Density | Terms > 50 | +30 | `term_count: 64`, token list |
| **Syntactic / AST** | Boolean Disjunctions | OR clauses > 15 | +30 | `disjunction_count: 22` |
| **Syntactic / AST** | Leading Wildcard (`*term`) | Unanchored leading wildcard | +50 | `wildcard_terms: ["*architect"]` |
| **Temporal / Velocity** | Sliding Window Rate Burst | Rate > 120% of limit | +40 | `rate: 74/60`, window timestamps |
| **Temporal / Velocity** | Micro-Burst Velocity | Inter-request delta < 100ms | +25 | `interval_ms: 45` |
| **Scraping / Crawling** | Monotonic Page Traversal | > 20 pages in 30 seconds | +45 | `pages_traversed: [1..25]` |
| **Data Scope / Boundary** | Deep Pagination Ceiling | `from + size > 10,000` | +35 | `offset: 15000, size: 50` |
| **Access / Identity** | Active Administrative Restriction| Matching actor/IP in registry | +100 | `restriction_id: REST-4D435A6B` |

---

### 3. Risk Levels & Threshold Mappings

```mermaid
stateDiagram-v2
    [*] --> Evaluating
    Evaluating --> NORMAL : Score < 25
    Evaluating --> LOW_RISK : Score 25 - 49
    Evaluating --> SUSPICIOUS : Score 50 - 74
    Evaluating --> HIGH_RISK : Score 75 - 99
    Evaluating --> CONFIRMED_ABUSE : Score >= 100 or Active Ban

    NORMAL --> ALLOW : Pass to search engine
    LOW_RISK --> THROTTLE : Optional micro-delay (50ms)
    SUSPICIOUS --> CHALLENGE : Step-up verification / Delay
    HIGH_RISK --> TEMPORARY_RESTRICTION : 15m Quarantine + Audit Alert
    CONFIRMED_ABUSE --> BLOCK : Hard 403 Forbidden
```

### Risk Level Definitions

1. `NORMAL` (Score: 0 - 24):
   - Standard recruiter or candidate search interaction. Zero security flags. Request allowed without impedance.
2. `LOW_RISK` (Score: 25 - 49):
   - Minor anomalies, such as a slightly elevated term count or minor velocity burst. Permitted, but logged in telemetry.
3. `SUSPICIOUS` (Score: 50 - 74):
   - Multiple correlated anomalies (e.g. leading wildcard combined with rapid paging). Subjected to artificial delay (tarpitting) or step-up challenge.
4. `HIGH_RISK` (Score: 75 - 99):
   - Pronounced abuse indicators (e.g. repeated rate limit breaches, deep offset paging, or Lucene FSA explosion queries). Enforces automatic temporary restriction.
5. `CONFIRMED_ABUSE` (Score: 100+):
   - Verified automated harvesting, cross-tenant intrusion, or active restriction violation. Immediate hard block (`HTTP 403`).

