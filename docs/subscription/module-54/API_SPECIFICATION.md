# Module 54: Super Admin Retention & Cohort Analytics API Specification

---

### 1. Base Controller Configuration

- **Controller**: `SuperAdminRetentionAnalyticsController.java`
- **Base Path**: `/api/super-admin/billing/retention`
- **Security**: `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`

---

### 2. Endpoints

#### 2.1 Executive Retention Summary
- **Endpoint**: `GET /api/super-admin/billing/retention/summary`
- **Query Parameters**:
  - `startDate` (optional, ISO `yyyy-MM-dd`)
  - `endDate` (optional, ISO `yyyy-MM-dd`)
- **Response**: `200 OK`
  - `RetentionExecutiveSummaryDto`:
    - `customerChurnRate`, `subscriptionChurnRate`
    - `customerRetentionRate`, `subscriptionRetentionRate`
    - `renewalSuccessRate`, `renewalFailureRate`
    - `trialConversionRate`, `reactivationRate`
    - `grossRevenueChurnRate`, `netRevenueRetentionRate`
    - Counts: `startingCustomers`, `lostCustomers`, `retainedCustomers`, `startingSubscriptions`, `churnedSubscriptions`, `retainedSubscriptions`
    - `churnedMrr`, `currency`, `periodStart`, `periodEnd`

#### 2.2 Monthly Cohort Retention Matrix
- **Endpoint**: `GET /api/super-admin/billing/retention/cohorts`
- **Query Parameters**:
  - `cohortType` (default `ACTIVATION_MONTH`)
  - `lookbackMonths` (default `6`, min 1, max 24)
- **Response**: `200 OK`
  - `CohortMatrixDto`:
    - `cohortType`, `generatedAt`
    - `rows`: List of `CohortRetentionRowDto`
      - `cohortName` (`YYYY-MM`)
      - `initialCohortSize`, `initialCohortMrr`
      - `month0RetentionRate` (100.0)
      - `month1RetentionRate` .. `month6RetentionRate` (nullable for unobserved future periods)
      - `month0RevenueRetentionRate` .. `month6RevenueRetentionRate`

#### 2.3 Renewal Performance Analytics
- **Endpoint**: `GET /api/super-admin/billing/retention/renewals`
- **Query Parameters**:
  - `startDate`, `endDate`
- **Response**: `200 OK`
  - `RenewalPerformanceDto`:
    - `totalRenewalsDue`, `successfulRenewals`, `failedRenewals`, `pendingRenewals`, `recoveredRenewals`
    - `renewalSuccessRate`, `renewalFailureRate`, `recoveryRate`
    - `periodStart`, `periodEnd`

#### 2.4 Plan Churn Breakdown
- **Endpoint**: `GET /api/super-admin/billing/retention/breakdown/plan`
- **Response**: `200 OK`
  - `List<PlanChurnBreakdownDto>`:
    - `planId`, `planName`
    - `totalSubscribers`, `churnedSubscribers`, `churnRate`, `churnedMrr`

#### 2.5 Segment Churn Breakdown
- **Endpoint**: `GET /api/super-admin/billing/retention/breakdown/segment`
- **Response**: `200 OK`
  - `List<SegmentChurnBreakdownDto>`:
    - `segmentName` (`ORGANIZATION`, `INDIVIDUAL`)
    - `totalSubscribers`, `churnedSubscribers`, `churnRate`, `churnedMrr`

#### 2.6 Paginated Churned Subscribers Drilldown
- **Endpoint**: `GET /api/super-admin/billing/retention/drilldown/churned`
- **Query Parameters**:
  - `page` (default 0)
  - `size` (default 20)
- **Response**: `200 OK`
  - `Page<ChurnedSubscriberDrilldownDto>`:
    - `subscriptionId`, `billingAccountId`, `subscriberName`, `planName`, `billingInterval`, `normalizedMrr`, `currency`, `lifecycleStatus`, `churnDate`, `reason`

#### 2.7 Historical Retention Snapshots
- **Endpoint**: `GET /api/super-admin/billing/retention/snapshots`
- **Query Parameters**:
  - `limit` (default 30)
- **Response**: `200 OK`
  - `List<RetentionMetricSnapshotEntity>`

#### 2.8 Generate / Backfill Retention Snapshot
- **Endpoint**: `POST /api/super-admin/billing/retention/snapshots`
- **Request Body**: `RetentionSnapshotGenerateRequest` (`snapshotDate`, `periodType`, `cohortType`)
- **Response**: `200 OK`
  - `RetentionMetricSnapshotEntity`

#### 2.9 CSV Export
- **Endpoint**: `GET /api/super-admin/billing/retention/export`
- **Headers**: `Content-Type: text/csv`, `Content-Disposition: attachment; filename="retention_summary_report.csv"`
- **Response**: `200 OK` (CSV stream with audit trail logging)
