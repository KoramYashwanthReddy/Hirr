# Module 30: Aggregation & Period Calculation

## 1. Authoritative Period Boundaries
- Billing periods are derived strictly from the active `SubscriptionEntity` (`currentPeriodStart` and `currentPeriodEnd`).
- **Boundary Convention**: Inclusive Start, Exclusive End ($[\text{start}, \text{end})$).
  $$\text{eventTimestamp} \in [\text{periodStart}, \text{periodEnd})$$
- Handles calendar variations:
  - Month-end dates (e.g. Jan 31 to Feb 28/29).
  - Leap years.
  - Annual, quarterly, and custom billing intervals.

## 2. Aggregation Semantics
Module 30 executes SQL aggregate queries against indexed `billing_usage_records` via `UsageAggregationService`:
| Method | Description | Applicable Metrics |
| :--- | :--- | :--- |
| `SUM` | Total units consumed across the interval | Resume parses, AI requests, API calls |
| `COUNT` | Total number of recorded events | Candidate searches, profile views |
| `MAX` | Highest gauge value recorded in the interval | Peak concurrent connections |
| `LAST` | Most recent recorded state | Storage volume |
| `UNIQUE_COUNT` | Distinct count of resource identifiers | Distinct job postings published |

Net consumption formula:
$$\text{Net Usage} = \max(0, \text{Raw Usage} + \text{Applied Adjustments})$$
