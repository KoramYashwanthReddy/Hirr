# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 05: SECURITY & DATA PRIVACY SPECIFICATION

## 1. Executive Summary

Module 05 implements the advanced persistence tier for user recommendation preferences, audit/reproducibility history, and automated data retention. This specification establishes the security boundaries, tenant isolation rules, privacy guarantees, and administrative exclusion policies governing Module 05 data access.

---

## 2. Authentication & Authorization Boundaries

### 2.1 Principal Resolution
* Direct client-supplied IDs (e.g. `userId` in query parameters or request bodies) are **never** treated as proof of identity or authorization.
* The authenticated principal is resolved strictly via `SecurityUtils.getCurrentUser()` from the validated Spring Security `SecurityContextHolder`.
* Every service layer call asserts non-null identity before proceeding with persistence or query operations.

### 2.2 Cross-User Isolation
* **Preferences**: A user can only view (`GET /api/v1/recommendations/preferences`), update (`PUT /api/v1/recommendations/preferences`), or reset (`DELETE /api/v1/recommendations/preferences`) their own preferences. Repository queries filter by the resolved authenticated `User.getId()`.
* **History**: Feed history (`GET /api/v1/recommendations/history`) is strictly filtered by the resolved `userId`. Users cannot query history records belonging to other users.
* **Feedback**: Feedback records remain private to the providing user and are bounded by `userId = :userId`.

---

## 3. Administrative Exclusion Policy

### 3.1 Policy Rule
Under no circumstances may platform administrative accounts (`ADMIN`, `SUPER_ADMIN`) generate, configure, receive, or store candidate/job recommendations, nor may they populate user preference records.

### 3.2 Service Layer Enforcement
* Enforced across `RecommendationPreferenceServiceImpl`, `RecommendationHistoryServiceImpl`, and existing `RecommendationServiceImpl` via:
  ```java
  private void assertUserNotAdmin(User user) {
      if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
          throw new SecurityException("Administrative users cannot configure recommendation preferences or receive recommendation feeds");
      }
  }
  ```
* Attempting to access or mutate recommendation preferences or history as `ADMIN` results in an immediate `SecurityException` (`403 Forbidden`).

---

## 4. Multi-Tenant Data Isolation

### 4.1 Company Requisition Feeds
* Company-side roles (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) accessing candidate recommendation history or requisition feeds must operate strictly within their verified company tenancy.
* The `tenant_id` column in `recommendation_history` stores the tenant reference for company-scoped recommendations.
* Queries for tenant history filter by `tenant_id` to prevent cross-company data leakage.

---

## 5. Data Privacy & Minimization

### 5.1 No PII in History or Preferences
* `recommendation_history` stores only metadata (`recommended_entity_id`, `category`, `score`, `rank_position`, `algorithm_version`, `tracking_token`).
* No sensitive PII (e.g., resumes, private email addresses, salary history, SSN/IDs) is stored in recommendation persistence models.
* `user_recommendation_preferences` stores only categorical controls (`preferred_job_types`, `preferred_locations`, `excluded_categories`, `min_score_threshold`, `notifications_enabled`).

### 5.2 Sanitized Logging
* Log statements in `RecommendationPreferenceServiceImpl`, `RecommendationHistoryServiceImpl`, and `RecommendationDataRetentionServiceImpl` log only entity IDs, record counts, and operation summaries.
* Raw payloads, tokens, and PII are excluded from logging output to prevent credential and privacy leaks.

---

## 6. Retention, Expiration, and Right to be Forgotten

### 6.1 Bounded Expiration
* All `recommendation_history` records default to a 90-day retention window (`expires_at = NOW() + 90 days`).
* Impressions older than 180 days are considered stale and eligible for cleanup.

### 6.2 Retention Cleanup Lifecycle
* `RecommendationDataRetentionService` executes bounded transactional batch purges:
  - `deleteExpiredHistory(LocalDateTime now)`
  - `deleteOldImpressions(LocalDateTime cutoff)`
* Cleanup operations are restricted to `ADMIN` or internal scheduled batch tasks (`POST /api/v1/recommendations/history/cleanup`).
* All operations are idempotent and prevent database connection exhaustion.
