# HUSP Module 78 — Zero and Low Result Classification

## Search Outcome Detection, State Differentiation, and Threshold Configuration

### 1. Classification Categories

The recovery engine assigns every search outcome into one of six mutually exclusive logical classifications:

| Classification | Condition | Description & Action |
| :--- | :--- | :--- |
| `ZERO_RESULTS` | `totalResults == 0` without conflicting filters | Genuine empty outcome. Recommends keyword, skill, and location alternatives. |
| `LOW_RESULTS` | `0 < totalResults < threshold` (default 3) | Sub-optimal yield. Recommends optional broadening without replacing results. |
| `SEARCH_ERROR` | `isError == true` or execution exception | Infrastructure or upstream cluster failure. Must **NEVER** be displayed as zero results. |
| `INVALID_QUERY` | Syntax error (unclosed quotes, unbalanced parens) | Query formatting failure. Emits syntax correction recommendations. |
| `FILTERED_OUT` | `totalResults == 0` with 2+ active filters | Content matches query, but restrictive filters eliminated all items. Suggests filter relaxation. |
| `NO_RECOVERY_REQUIRED` | `totalResults >= threshold` | Search executed successfully with sufficient yield. No recovery action needed. |

---

### 2. Low-Yield Threshold Configuration

The default low-result threshold is **3**.
Recruiters reviewing specialized senior candidate pools or executive searches may find 3 candidates acceptable, whereas high-volume graduate hiring may consider 10 low.
The threshold is configurable via:
- Request parameter: `RecoveryAnalysisRequest.lowResultThreshold`
- Global system configuration: `ZeroResultRecoveryConfig.lowResultThreshold`
- Authenticated recruiter defaults: `GET /api/v1/search/zero-result-recovery/config`

---

### 3. Execution Failure Distinction

A fundamental reliability mandate:
> **Never confuse a cluster outage with a zero-result search.**
If an OpenSearch query fails due to circuit-breaker trips, connection timeout, or index unavailability, the search service reports `isError: true`. The recovery engine classifies this as `SEARCH_ERROR` and informs the recruiter that the service encountered an operational delay rather than presenting an empty talent pool.

