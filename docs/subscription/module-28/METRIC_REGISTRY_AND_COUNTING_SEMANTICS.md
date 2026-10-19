# Module 28: Metric Registry & Counting Semantics

## 1. Centralized Metric Catalog Overview

The HirrApp Usage Metering Engine enforces that consumption cannot be recorded against arbitrary or unvalidated metric keys. Every measured resource maps to an explicitly defined entry in the `billing_usage_metrics` catalog.

Each definition defines:
- **`metric_key`**: Immutable machine-readable slug (e.g. `job_postings`, `resume_parses`, `ai_requests`).
- **`metric_type`**: Operational dimension category (`EVENT`, `GAUGE`, `CUMULATIVE`, `UNIQUE_RESOURCE`).
- **`aggregation_method`**: Standard mathematical calculation (`SUM`, `COUNT`, `MAX`, `LAST`, `UNIQUE_COUNT`).
- **`measurement_unit`**: Display and validation unit (`postings`, `parses`, `exports`, `requests`, `runs`, `seats`, `bytes`).
- **`is_billable`**: Indicates whether consumption directly informs invoicing or overage calculations.
- **`is_quota_limited`**: Indicates whether the metric is bound to subscription tier quota ceilings evaluated via Module 26.
- **`status`**: Controlled lifecycle status (`ACTIVE`, `INACTIVE`, `DEPRECATED`). Inactive metrics reject recording attempts with HTTP 400 Bad Request.

---

## 2. Seeded Metric Catalog & Semantics

| Metric Key | Metric Type | Aggregation Method | Unit | Billable | Quota Limited | Real HirrApp Semantics & Instrumentation Boundary |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `job_postings` | `EVENT` | `COUNT` | `postings` | Yes | Yes | Recorded when a recruiter creates or publishes a new job posting record. |
| `resume_parses` | `EVENT` | `COUNT` | `parses` | Yes | Yes | Recorded upon successful completion of resume text extraction/parsing by the resume pipeline. |
| `resume_exports` | `EVENT` | `COUNT` | `exports` | Yes | Yes | Recorded upon successful generation of PDF or DOCX resume downloads. |
| `ai_requests` | `EVENT` | `COUNT` | `requests` | Yes | Yes | Recorded after successful AI-driven resume enhancement, interview question generation, or job description synthesis. |
| `automation_runs` | `EVENT` | `COUNT` | `runs` | Yes | Yes | Recorded upon successful execution of scheduled candidate follow-up or job match automations. |
| `api_requests` | `EVENT` | `COUNT` | `requests` | Yes | Yes | Recorded for billable external API requests passing server authentication gates. |
| `recruiter_seats` | `GAUGE` | `MAX` | `seats` | Yes | Yes | Measured as the maximum number of active recruiter company seats occupied during the billing period. |
| `candidate_searches`| `EVENT` | `COUNT` | `searches` | No | Yes | Recorded when recruiter executes candidate database talent search queries. |

---

## 3. Counting Semantics & Lifecycle Disambiguation

### 3.1 Event-Based Metrics vs. Resource Mutability
- Updating, deactivating, or archiving an existing job posting does **not** record additional `job_postings` consumption. Only distinct creation/publishing events generate usage records.
- Failed operations (e.g., resume parsing throwing an unhandled format exception or invalid file format) abort before reaching the recording boundary, ensuring zero false consumption records.

### 3.2 Gauge Metrics
- Gauge metrics (e.g., `recruiter_seats`) capture state snapshots. The period aggregate evaluates to `MAX` over the billing cycle, preventing short-term allocation manipulation while accurately capturing peak resource utilization.

### 3.3 Numeric Representation & Precision
- HirrApp strictly uses `BigDecimal` and `NUMERIC(18, 4)` for all consumption and adjustment quantities.
- IEEE floating-point primitives (`float`, `double`) are banned to eliminate floating-point precision drift.
