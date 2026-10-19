# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 07: REST API & SECURITY SPECIFICATION

## 1. Endpoints Overview

All tracking and signal endpoints are secured under `/api/v1/recommendations/tracking`:

| Method | Route | Description | Request Body | Response Body |
|---|---|---|---|---|
| `POST` | `/api/v1/recommendations/tracking/impressions` | Records a single recommendation impression | `ImpressionRecordRequest` | `ApiResponse<RecommendationImpression>` |
| `POST` | `/api/v1/recommendations/tracking/impressions/batch` | Records a batch of impressions (max 100) | `BatchImpressionRequest` | `ApiResponse<List<RecommendationImpression>>` |
| `POST` | `/api/v1/recommendations/tracking/activities` | Records a user interaction or engagement event | `ActivityRecordRequest` | `ApiResponse<RecommendationActivityDto>` |
| `POST` | `/api/v1/recommendations/tracking/activities/batch` | Records a batch of user activities (max 100) | `BatchActivityRequest` | `ApiResponse<List<RecommendationActivityDto>>` |
| `GET` | `/api/v1/recommendations/tracking/activities/my` | Retrieves authenticated user's recent activity stream | Query params (`page`, `size`) | `ApiResponse<PageResponse<RecommendationActivityDto>>` |
| `GET` | `/api/v1/recommendations/tracking/signals/summary` | Retrieves user's aggregated behavioral signal breakdown | None | `ApiResponse<RecommendationSignalSummaryDto>` |

---

## 2. Security & Tenant Isolation Enforcement

### 2.1 Identity Binding
Client-supplied user IDs or tenant IDs are never trusted or accepted. The target user identity is derived strictly from the Spring Security authenticated context:
```java
@AuthenticationPrincipal UserPrincipal principal
```

### 2.2 Administrative Exclusion Policy
Platform administrators (`ADMIN`, `SUPER_ADMIN`) are strictly barred from submitting recommendation tracking signals or viewing personal recommendation activity:
```java
securityValidator.assertUserNotAdmin(principal);
```
Violations immediately throw `AccessDeniedException` (HTTP 403 Forbidden).

### 2.3 Protection Against Abuse & Malicious Payloads
* **Batch Sizing Enforcement**: `BatchImpressionRequest` and `BatchActivityRequest` enforce `@Size(max = 100)`. Batches larger than 100 items are rejected with HTTP 400 Bad Request.
* **Allowlist Validation**: Activity types and categories are strictly validated against enum definitions.
* **Position Bounds**: Ranking positions must be non-negative integers (`@Min(0)`).
* **Metadata Sanitization**: Metadata is bounded to 1,000 characters to prevent database bloating.

---

## 3. Cache Invalidation & Event Guarantees

* When a positive engagement (`JOB_SAVED`, `JOB_APPLIED`) or negative engagement (`JOB_DISMISSED`) is recorded, `CacheInvalidationService.invalidateUserDashboard(userId)` is triggered to clear stale recommendation feeds.
* Cache evictions are wrapped in non-blocking try-catch blocks to prevent Redis outages from rolling back durable PostgreSQL transactions.
