# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 03: RECOMMENDATION DATA PERSISTENCE, SCHEMA & REPOSITORIES
### DOCUMENT 05: API & FRONTEND INTEGRATION SPECIFICATION

---

## 1. Overview

Module 03 establishes the backend data persistence and schema foundation. It does not introduce breaking API changes to existing endpoints or UI clients. Instead, it prepares the persistent storage required to activate the recommendation feeds and bookmarking interfaces in upcoming modules.

---

## 2. Existing Endpoints & Repositories Inspected

### A. Saved Jobs in `SuperAdminServiceImpl`
- Previously, `SuperAdminServiceImpl.getUserSavedJobs(Long userId)` was a placeholder returning `Collections.emptyList()`.
- With `user_saved_jobs` and `UserSavedJobRepository` now implemented, this query can immediately be backed by persistent data (`userSavedJobRepository.findByUserId(userId)`).

### B. Network Discovery Endpoints
- `GET /api/v1/network/discovery/people` and `GET /api/v1/network/discovery/companies` remain completely backward compatible and operational.
- Verified via:
  - `NetworkDiscoveryServiceTest`: 4/4 passing.
  - `network-discovery-recommendations.test.mjs`: 5/5 passing.

---

## 3. Frontend Integration Touchpoints

| Workspace File | Integration Purpose | Module Phase |
| :--- | :--- | :--- |
| `static/js/jobs.js` | User clicks 'Save Job' / 'Bookmark' -> calls `saveJob()`; feedback recorded as `SAVE` | Module 10 |
| `static/js/network-discovery.js` | User dismisses a suggested peer -> calls `recordFeedback(userId, PEOPLE, targetId, DISMISS)` | Module 15 |
| `static/js/candidates.api.js` | Recruiter marks candidate as relevant -> calls `recordFeedback(userId, CANDIDATES, candidateId, RELEVANT)` | Module 20 |

---

## 4. Cache & Event Integration Details

1. **Redis Cache Coordination:**
   - Injected `CacheInvalidationService` into `RecommendationPersistenceServiceImpl`.
   - When a job is saved or unsaved, `cacheInvalidationService.invalidateUserDashboard(userId)` is automatically triggered to keep the dashboard bookmark counter in sync.
2. **Event Integration (Deferred to Module 05 / 31):**
   - Outbox events for recommendation updates are documented for Phase 7 (Real-Time & Event Triggers). No premature event bus mutation was introduced in Module 03.
