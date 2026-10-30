# Module 54: Subscription Entitlements & Quotas

## 1. Overview
Talent pools and candidate cohorts are integrated into HirrApp's centralized, authoritative **Feature Entitlement Matrix** (`FeatureEntitlementMatrixServiceImpl` & `EntitlementEvaluationServiceImpl`).

---

## 2. Entitlement Matrix Specifications

### 2.1 Feature: `TALENT_POOLS`
- **Feature Code:** `TALENT_POOLS`
- **Feature Name:** Recruiter Talent Pools & Pipeline Organization
- **Description:** Company-scoped talent pool creation, candidate membership, recruitment tags, notes, and activity timeline.
- **Audience:** `PlanAudience.COMPANY`
- **Category:** `EntitlementCategory.CANDIDATE_SOURCING`
- **Allowed Roles:** `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN`
- **Quotas by Subscription Tier:**
  - **Free Tier:** 3 active talent pools
  - **Pro Tier:** 25 active talent pools
  - **Enterprise Tier:** Unlimited (`-1L`)
- **Enforcement Point:** `RecruiterTalentPoolServiceImpl.createPool()`

### 2.2 Feature: `TALENT_POOLS_ADVANCED`
- **Feature Code:** `TALENT_POOLS_ADVANCED`
- **Feature Name:** Saved Candidate Cohorts & Rediscovery Automation
- **Description:** Save reusable dynamic search cohorts, cross-pool filtering, and candidate rediscovery queries.
- **Audience:** `PlanAudience.COMPANY`
- **Category:** `EntitlementCategory.CANDIDATE_SOURCING`
- **Allowed Roles:** `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN`
- **Quotas by Subscription Tier:**
  - **Free Tier:** Not included (`0` saved cohorts)
  - **Pro Tier:** 20 saved candidate cohorts
  - **Enterprise Tier:** Unlimited (`-1L`)
- **Enforcement Points:**
  - `RecruiterTalentPoolServiceImpl.createCohort()`
  - `RecruiterTalentPoolServiceImpl.executeCohort()`

