# Module 32: Quality Metrics & Evaluation Methodology

## 1. Formal Metric Catalog & Mathematical Definitions

Module 32 standardizes 8 core recommendation quality metrics with precise numerators, denominators, and statistical boundaries:

### 1.1 Feedback Coverage Rate ($C_{fdb}$)
Measures the proportion of delivered recommendations that received an explicit feedback signal.
$$C_{fdb} = \min\left(100.0, \frac{N_{feedbacks}}{N_{impressions}} \times 100\%\right)$$
*Benchmark Threshold:* $\ge 10.0\%$ (Lower coverage triggers `LOW_FEEDBACK_COVERAGE` finding).

### 1.2 Positive Feedback Rate ($R_{pos}$)
Measures the proportion of valid feedback responses that are affirmative (`RELEVANT`, `HELPFUL`, `POSITIVE_FEEDBACK`, `OUTCOME_ACTIONED`).
$$R_{pos} = \frac{N_{positive\_feedbacks}}{N_{feedbacks}} \times 100\%$$
*SLA Threshold:* $\ge 60.0\%$ (Below threshold triggers `QUALITY_DEGRADATION` finding).

### 1.3 Dismissal Rate ($R_{dis}$)
Measures the frequency with which users explicitly dismiss or hide recommendations.
$$R_{dis} = \frac{N_{dismissals}}{N_{impressions}} \times 100\%$$
*SLA Threshold:* $\le 30.0\%$ (Above threshold triggers `HIGH_DISMISSAL_RATE` finding).

### 1.4 Action Rate ($R_{act}$)
Measures downstream user engagement (applications submitted, jobs saved, recruiter next steps completed).
$$R_{act} = \frac{N_{activities} + N_{actioned\_feedbacks}}{N_{impressions}} \times 100\%$$

### 1.5 Stale Recommendation Rate ($R_{stale}$)
Measures recommendations referencing inactive, closed, or filled requisitions.
$$R_{stale} = \frac{N_{stale\_impressions}}{N_{impressions}} \times 100\%$$
*SLA Threshold:* $\le 15.0\%$ (Above threshold triggers `STALE_RATE_EXCEEDED` finding).

### 1.6 Explanation Completeness Rate ($R_{exp}$)
Measures the percentage of evaluated matches with full, traceable evidence strings.
$$R_{exp} = \frac{N_{complete\_explanations}}{N_{evaluated}} \times 100\%$$
*SLA Threshold:* $\ge 95.0\%$ (Below threshold triggers `EXPLANATION_INCOMPLETE` finding).

### 1.7 Data Quality Failure Rate ($R_{dq}$)
Measures explicit reports of outdated, incorrect, or missing candidate/job attributes (`INCORRECT_DATA`).
$$R_{dq} = \frac{N_{incorrect\_data\_reports}}{N_{evaluated}} \times 100\%$$
*SLA Threshold:* $\le 5.0\%$ (Above threshold triggers `DATA_QUALITY_ANOMALY` finding).

### 1.8 Duplicate Recommendation Rate ($R_{dup}$)
Measures identical recommendation deliveries to the same user within the observation window.
$$R_{dup} = \frac{N_{duplicate\_impressions}}{N_{impressions}} \times 100\%$$

---

## 2. Statistical Reliability & Sample Size Safeguards

Small sample sizes can cause extreme volatility in percentage rates. Module 32 incorporates statistical sample-size safeguards:
- **Reliability Minimums**: An evaluation run is marked `sampleSizeReliable = true` if:
  $$N_{impressions} \ge 20 \quad \text{OR} \quad N_{feedbacks} \ge 10$$
- If sample size falls below these minimums:
  - `sampleSizeWarning` is appended to the metric response.
  - Automated finding generation is suppressed to avoid false-positive alert storms.

---

## 3. Evaluation Run Execution Workflow

```mermaid
stateDiagram-v2
    [*] --> Triggered : Manual API or Scheduled Run
    Triggered --> Sampling : Gather impressions & feedbacks in window
    Sampling --> RateComputation : Compute 8 Quality Metrics
    RateComputation --> SampleCheck : Check Minimum Sample Size
    SampleCheck --> AnomalyCheck : Reliable? (>=20 imp or >=10 fdb)
    SampleCheck --> PersistRun : Low Sample (Flag Warning)
    AnomalyCheck --> AutoGenerateFindings : Breach SLA Threshold?
    AnomalyCheck --> PersistRun : All Metrics Normal
    AutoGenerateFindings --> PersistRun : Save Findings (Status: NEW)
    PersistRun --> AuditEntry : Log Governance Audit
    AuditEntry --> [*] : Completed (Status: COMPLETED)
```

Each run is persisted in `recommendation_evaluation_runs` with its immutable metrics, execution summary, and caller identity.

