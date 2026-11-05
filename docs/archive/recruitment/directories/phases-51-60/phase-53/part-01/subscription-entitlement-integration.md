# Subscription Entitlement Integration — Module 53

## Canonical Feature Codes
Module 53 integrates directly with `FeatureEntitlementMatrixService`:

### 1. `CANDIDATE_CAREER_ANALYTICS` (Core Feature)
- **Target Audience**: `PlanAudience.INDIVIDUAL_USER`
- **Tiers Included**: `FREE`, `PRO`, `PREMIUM`
- **Capabilities**:
  - Full access to KPI overview metrics (Total Applications, Response Rate, Interview Rate, Offer Rate).
  - 5-stage application progression funnel.
  - Interview round & delivery breakdown.
  - Response-time elapsed distributions and median calculations.
  - Fixed standard lookback window (up to 90 days).
  - Setting and tracking monthly application & interview targets.
  - Paginated drill-down table for stages.

### 2. `CANDIDATE_CAREER_ANALYTICS_ADVANCED` (Advanced Feature)
- **Target Audience**: `PlanAudience.INDIVIDUAL_USER`
- **Tiers Included**: `PRO`, `PREMIUM`
- **Capabilities**:
  - Unlimited historical lookback windows (6 months, 12 months, all time).
  - Custom date ranges (`customStart`, `customEnd`).
  - Period-over-period velocity comparison with automated deltas.
  - Full RFC 4180 CSV export download.

---

## Enforcement Strategy
- **4-Tier Centralized Matrix**: Access is verified through `FeatureEntitlementMatrixService.evaluateAccess(User caller, String featureCode, null, userId, null)`.
- **Soft Clamping on Time Windows**: Free tier users requesting `LAST_6_MONTHS` or `LAST_YEAR` have their range automatically clamped to 90 days rather than hard-failing, with a prompt indicating Pro upgrade availability.
- **Hard Enforcement on Premium Endpoints**:
  - `GET /api/v1/candidates/analytics/comparison`: Rejects Free tier with `AccessDeniedException` (HTTP 403).
  - `GET /api/v1/candidates/analytics/export/csv`: Rejects Free tier with `AccessDeniedException` (HTTP 403).
  - Custom date ranges beyond 90 days: Rejects Free tier with `AccessDeniedException` (HTTP 403).

