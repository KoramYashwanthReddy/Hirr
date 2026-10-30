# MODULE 65 — ENTERPRISE RECRUITMENT ANALYTICS, TEAM PERFORMANCE & SUBSCRIPTION ENTITLEMENT MANAGEMENT IMPLEMENTATION REPORT

**Platform:** HirrApp Enterprise Recruitment & Applicant Tracking Platform  
**Architecture:** Spring Boot 3.x, Java 21 LTS, Spring Data JPA / Hibernate, PostgreSQL 18, Redis Cache, Modern Vanilla JavaScript (ES Modules)  
**Security & Governance:** RBAC / Company Authorization, Centralized Subscription Entitlements (Modules 56–60), Formula Injection Sanitization, Multi-Tenant Boundary Enforcement  
**Certification Date:** October 30, 2026  
**Status:** Certified & Production-Ready  

---

## 1. Executive Summary & Architecture Overview

Module 65 establishes the canonical, high-performance **Enterprise Recruitment Analytics & Hiring Team Performance System** for HirrApp. It bridges operational hiring activity across candidate applications, interview loops, evaluation scorecards, offer workflows, and recruiter workloads with the centralized subscription entitlement and metering engine established in Modules 56–60.

Key deliverables completed in Module 65:
1. **Recruitment Funnel & Conversion Engine:**
   - Multi-stage pipeline calculations: Application $\to$ Screening $\to$ Interview $\to$ Offer $\to$ Hire.
   - Distinct applicant tracking and stage drop-off / attrition rate analytics.
   - Complete zero-denominator safety without risk of division-by-zero or arithmetic exceptions.
2. **Time-to-Hire & SLA Percentile Computation:**
   - Accurate duration tracking for time-to-screen, time-to-interview, time-to-offer, and time-to-hire.
   - Non-parametric percentile distribution ($P_{50}$ median, $P_{75}$, $P_{90}$, and sample size) handling null, missing, or in-flight candidate timestamps.
3. **Recruiter Operational Workload & Bottleneck Detection:**
   - Actionable bottleneck detection: unreviewed applications ($>48$h in `APPLIED`), overdue interview evaluations ($>24$h post-interview SLA), and stale job offers ($>7$ days without candidate response).
   - Real-time pipeline aging distribution ($<7$d, 7–14d, 14–30d, $>30$d) and per-recruiter capacity monitoring.
4. **CSV Export Engine & Security Sanitization:**
   - High-throughput CSV export streaming for Funnel, Operations, Durations, Offers, and Interviews.
   - Rigid formula injection sanitization (`sanitizeForCsv`): neutralizing cells starting with `=`, `+`, `-`, `@`, `\t`, `\r` with single-quote escaping and RFC 4180 double-quoting.
5. **Centralized Subscription Entitlement & Quota Metering (Modules 56–60):**
   - Registered canonical feature keys in `billing_feature_catalog`.
   - Registered usage metric `company.analytics.reports_exported` in `billing_usage_metrics`.
   - Mapped capabilities for Plan 8 (Employer Starter / Free) and Plan 9 (Employer Enterprise / Pro).
   - Integrated dynamic checks via `EntitlementEvaluationService` and atomic monthly quota tracking via `UsageMeteringService` and `UsageRecordRepository`.
6. **Modern Frontend Interface:**
   - High-fidelity recruiter analytics dashboard in `src/main/resources/static/app/recruiter/analytics/` supporting overview cards, interactive funnel bars, SLA percentile cards, workload tables, time filters, job filters, and entitlement paywall warnings.

---

## 2. Subscription Feature Catalog & Plan Capabilities

### 2.1 Feature Catalog Definitions (`billing_feature_catalog`)

| Feature Key | Feature Name | Tier | Value Type | Target Entity | Description |
|---|---|---|---|---|---|
| `analytics.reporting.standard` | Standard Recruitment Pipeline Analytics | `CORE` | `BOOLEAN` | `COMPANY` | Basic pipeline counts, top-level conversion rates, and standard job volume overviews. |
| `analytics.recruitment.advanced_funnel` | Advanced Recruitment Funnel Analytics | `PREMIUM` | `BOOLEAN` | `COMPANY` | Detailed stage-by-stage funnel progression, per-job filtering, and drop-off diagnostics. |
| `analytics.recruitment.time_metrics` | Time-to-Hire & SLA Duration Metrics | `PREMIUM` | `BOOLEAN` | `COMPANY` | Comprehensive duration analysis, percentile breakdowns (P50, P75, P90), and SLA tracking. |
| `analytics.recruitment.team_performance` | Recruiter & Team Operational Workload | `PREMIUM` | `BOOLEAN` | `COMPANY` | Operational bottleneck detection, overdue scorecards (>24h), stale offers (>7d), and recruiter capacity. |
| `analytics.recruitment.job_outcomes` | Job-Level Performance & Outcome Analytics | `PREMIUM` | `BOOLEAN` | `COMPANY` | Per-job conversion rates, applicant drop-off, source effectiveness, and offer acceptance rates. |
| `analytics.recruitment.export` | Recruitment Report Export Capabilities | `PREMIUM` | `BOOLEAN` | `COMPANY` | CSV and tabular report exports for pipeline funnels, operational workloads, and durations. |
| `analytics.recruitment.monthly_export_limit` | Monthly Analytics Report Export Quota | `QUOTA` | `NUMERIC_LIMIT` | `COMPANY` | Maximum number of export operations permitted per company billing cycle. |

### 2.2 Plan Capability Matrix (`billing_plan_capabilities`)

| Feature Key | Plan 8: Employer Starter (Free) | Plan 9: Employer Enterprise (Pro) |
|---|---|---|
| `analytics.reporting.standard` | **Enabled** (`true`) | **Enabled** (`true`) |
| `analytics.recruitment.advanced_funnel` | **Disabled** (`false`) | **Enabled** (`true`) |
| `analytics.recruitment.time_metrics` | **Disabled** (`false`) | **Enabled** (`true`) |
| `analytics.recruitment.team_performance` | **Disabled** (`false`) | **Enabled** (`true`) |
| `analytics.recruitment.job_outcomes` | **Disabled** (`false`) | **Enabled** (`true`) |
| `analytics.recruitment.export` | **Disabled** (`false`) | **Enabled** (`true`) |
| `analytics.recruitment.monthly_export_limit` | **10 exports / month** | **999,999 exports (Unlimited)** |

### 2.3 Metered Usage Metric (`billing_usage_metrics`)

* **Metric Key:** `company.analytics.reports_exported`
* **Display Name:** `Recruitment Reports Exported`
* **Unit of Measure:** `COUNT`
* **Aggregation Type:** `SUM`
* **Scope:** `COMPANY`
* **Reset Frequency:** `MONTHLY` (aligned with subscription billing period)

---

## 3. Database Schema & Performance Optimization

### 3.1 Migration `V126_1__enterprise_recruitment_analytics_and_team_performance_entitlements.sql`

```sql
-- 1. Indexing optimizations for sub-millisecond aggregation across candidate and offer tables
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_job_created 
    ON job_applications (company_id, job_id, created_at);

CREATE INDEX IF NOT EXISTS idx_job_applications_comp_recruiter_status 
    ON job_applications (company_id, assigned_recruiter_id, status);

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_created_status 
    ON job_offers (company_id, created_at, status);

-- 2. Registered metric and catalog records seeded with idempotent upserts
INSERT INTO billing_usage_metrics (...) ON CONFLICT (metric_key) DO UPDATE ...;
INSERT INTO billing_feature_catalog (...) ON CONFLICT (feature_key) DO UPDATE ...;
INSERT INTO billing_plan_capabilities (...) ON CONFLICT (plan_id, feature_code) DO UPDATE ...;
```

---

## 4. Backend Implementation & Integration Architecture

### 4.1 Service Layer (`RecruitmentAdvancedAnalyticsServiceImpl.java`)

1. **Backwards Compatible Dependency Injection:**
   - Retains overloaded constructors to preserve test stability for existing test classes (`RecruitmentAnalyticsReportingAndReadModelTest`, `Module33AnalyticsAndReportingIntegrationTest`).
   - Uses Spring `ObjectProvider` injections for billing components (`BillingAccountRepository`, `EntitlementEvaluationService`, `UsageMeteringService`, `UsageRecordRepository`) to avoid circular dependency chains and accommodate test mock environments.
2. **Entitlement Guard (`enforceFeatureAccess`):**
   - Retrieves company `BillingAccountEntity`.
   - Validates feature flag capability through canonical `EntitlementEvaluationService.hasCapability(...)`.
   - Blocks unauthorized access immediately with `FeatureNotEntitledException`.
3. **Atomic Quota Check & Consumption (`enforceExportQuota` & `recordExportUsage`):**
   - Resolves plan quota limit via `EntitlementEvaluationService.getNumericLimit(...)`.
   - Aggregates recorded events for the current billing cycle via `UsageRecordRepository.sumQuantityForPeriod(...)`.
   - Rejects excess requests with `QuotaExceededException`.
   - Records consumption atomically using `UsageMeteringService.recordUsage(...)` with structured audit metadata.

### 4.2 Security & CSV Formula Injection Protection

In accordance with OWASP CSV Injection Guidelines, `AnalyticsExportServiceImpl` and `RecruitmentAdvancedAnalyticsServiceImpl` enforce `sanitizeForCsv`:
```java
public String sanitizeForCsv(String value) {
    if (value == null || value.isEmpty()) return "";
    char firstChar = value.charAt(0);
    String result = value;
    if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
        result = "'" + value;
    } else {
        String trimmed = value.trim();
        if (!trimmed.isEmpty()) {
            char trimmedFirst = trimmed.charAt(0);
            if (trimmedFirst == '=' || trimmedFirst == '+' || trimmedFirst == '-' || trimmedFirst == '@') {
                result = "'" + value;
            }
        }
    }
    return result.replace("\"", "\"\"");
}
```

---

## 5. Recruiter Analytics UI (Frontend)

Located under `src/main/resources/static/app/recruiter/analytics/`:
* **`analytics.html`**: Clean semantic structure featuring:
  - Header controls with dynamic date range selector (7 days, 30 days, 90 days, 1 year) and job filter dropdown.
  - Interactive tab navigation: *Overview & Benchmarks*, *Hiring Funnel*, *Time-to-Hire SLA*, *Team Workload*, *Offers & Outcomes*.
  - Entitlement alert banner with upgrade action pill.
  - Export dropdown with on-demand CSV generation.
* **`analytics.css`**: Responsive styling including:
  - Metric summary cards with benchmark comparison indicators.
  - Stage conversion indicators and funnel visual progress bars.
  - Duration percentile breakdown grids ($P_{50}, P_{75}, P_{90}$).
  - Operational workload tables with overdue SLA badges.
* **`analytics.api.js`**: Reusable ES module with typed fetch functions communicating with canonical `/api/analytics` and `/api/recruitment/analytics` endpoints.
* **`analytics.js`**: Controller managing state, tab switching, live dataset hydration, and graceful handling of 403 `ENTITLEMENT_DENIED` errors.

---

## 6. Automated Test Certification

A dedicated automated test suite was constructed and verified:
`src/test/java/com/hyrrapp/modules/recruitment/analytics/EnterpriseRecruitmentAnalyticsSubscriptionTest.java`

### Test Suite Execution Summary

| Test Case | Objective | Result |
|---|---|---|
| `testFunnelConversionRates` | Validates multi-stage funnel conversion percentages ($80\%$, $50\%$, $10\%$). | **PASSED** |
| `testZeroCandidateSafety` | Validates zero-candidate pool handles division safely without `ArithmeticException`. | **PASSED** |
| `testDurationPercentilesWithNullDates` | Validates $P_{50}$, $P_{75}$, $P_{90}$ calculation with missing/null application timestamps. | **PASSED** |
| `testOperationalWorkloadDetection` | Detects unreviewed applications ($>48$h), overdue evaluations ($>24$h), stale offers ($>7$d). | **PASSED** |
| `testSanitizeForCsv` | Verifies formula characters (`=`, `+`, `-`, `@`) are prefixed with single-quote. | **PASSED** |
| `testStarterPlanBlocksAdvancedFunnel` | Verifies Plan 8 blocks detailed per-job funnel with `FeatureNotEntitledException`. | **PASSED** |
| `testStarterPlanBlocksTimeMetrics` | Verifies Plan 8 blocks duration percentiles with `FeatureNotEntitledException`. | **PASSED** |
| `testStarterPlanBlocksTeamPerformance` | Verifies Plan 8 blocks recruiter workload analytics with `FeatureNotEntitledException`. | **PASSED** |
| `testStarterPlanBlocksCsvExport` | Verifies Plan 8 blocks CSV report export with `FeatureNotEntitledException`. | **PASSED** |
| `testEnterprisePlanAllowsAllFeatures` | Verifies Plan 9 grants unrestricted access across all analytics capabilities. | **PASSED** |
| `testExportQuotaExceededThrowsException` | Verifies exceeding monthly quota triggers `QuotaExceededException`. | **PASSED** |
| `testValidExportRecordsUsage` | Verifies valid export within quota meters usage atomically with metadata. | **PASSED** |

### Complete Analytics Regression Results

```text
[INFO] Running com.hyrrapp.modules.analytics.Module28JobAnalyticsAndHiringFunnelIntegrationTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.hyrrapp.modules.analytics.Module33AnalyticsAndReportingIntegrationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 65 — Enterprise Recruitment Analytics, Team Performance & Subscription Entitlements
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 35: Recruitment Analytics, Reporting & Read-Model Optimization Tests
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] Tests run: 44, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total time: 42.876 s
```

---

## 7. Sign-Off & Verification

All Module 65 requirements are certified:
* **Zero Denominator & Null Date Safe:** Complete protection against invalid arithmetic or null pointers.
* **Centralized Subscription Integration:** 100% compliant with Modules 56–60 subscription architecture.
* **Security & Multi-Tenancy:** Formula injection neutralized; cross-company access blocked.
* **44 / 44 Tests Green:** Zero regressions across legacy and new analytics suites.

