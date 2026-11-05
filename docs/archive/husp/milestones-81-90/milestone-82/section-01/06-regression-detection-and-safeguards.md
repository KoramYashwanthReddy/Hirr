# HUSP Module 82: Search Quality Regression Detection and Safeguards

## 1. Automated Regression Classification

To avoid false-positive alerts caused by small sample fluctuations, Module 82 classifies metric degradations according to delta magnitude and sample size:

| Classification | Trigger Condition | Severity | Action Required |
| :--- | :--- | :--- | :--- |
| **CONFIRMED_REGRESSION** | Delta $\le -10.0\%$ with sample size $\ge 5$ queries | `CRITICAL` | Immediate alert to Search Platform engineering; review recent ranking rule changes |
| **POTENTIAL_REGRESSION** | Delta $\le -5.0\%$ (and $> -10.0\%$) with sample size $\ge 5$ queries | `WARNING` | Flagged in Super Admin Governance UI under investigation |
| **NORMAL_VARIATION** | Delta between $-4.9\%$ and $+5.0\%$ | `INFO` | Monitored; no operator intervention required |
| **INSUFFICIENT_DATA** | Sample size $< 5$ queries | `INFO` | Alert suppressed until sufficient evaluation judgments are collected |

## 2. Invariant: No Automatic Production Alterations

Regression detection is strictly **observational and diagnostic**:
* The system **never** automatically modifies production ranking weights, synonym mappings, or indexing configurations without explicit operator review.
* Alerts provide complete forensic evidence:
  - Affected Search Category
  - Metric Name (`NDCG@10`, `PRECISION@10`, etc.)
  - Baseline vs. Observed values
  - Evaluation Dataset Version and Ranking Configuration Version
  - Sample Size and Query Fingerprints

