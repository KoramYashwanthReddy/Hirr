# Module 32: Recommendation Feedback Domain & API Contracts

## 1. Overview

Recommendation feedback provides the empirical foundation for quality evaluation, dismissal analysis, and operational tuning. Module 32 formalizes the feedback domain model, introduces specialized governance categories, enforces actor authorization, and protects candidate and company privacy.

---

## 2. Feedback Category Taxonomy

The canonical `FeedbackType` enum supports both standard interaction signals and Module 32 governance-specific feedback categories:

| Feedback Category | Signal Polarity | Suppress Target | Intended Context & Governance Purpose |
| :--- | :---: | :---: | :--- |
| `HELPFUL` | Positive | No | Explicit positive signal that recommendation was actionable and useful. |
| `NOT_HELPFUL` | Negative | Yes | Explicit negative signal that recommendation did not meet user need. |
| `RELEVANT` | Positive | No | Candidate/recruiter confirms strong profile/job alignment. |
| `NOT_RELEVANT` | Negative | Yes | Mismatched skills or domain experience. |
| `INCORRECT_DATA` | Negative | Yes | Recommendation generated on obsolete, inaccurate, or missing data. Triggers data quality metric accounting. |
| `OUTCOME_ACTIONED` | Positive | No | User completed the recommended next step or job application. |
| `DISMISS` | Negative | Yes | User removed card from feed view without negative affinity penalty. |
| `SAVE` | Positive | No | Candidate or recruiter bookmarked entity for future follow-up. |
| `APPLIED` | Positive | No | Candidate initiated or completed job application. |
| `INAPPROPRIATE` | Negative | Yes | Flagged for content policy or spam. |

---

## 3. Data Model & Tenancy Safeguards

Feedback records are stored in the `recommendation_feedback` table:

```sql
CREATE TABLE recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    tracking_id VARCHAR(100),
    company_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    dismissed_at TIMESTAMP,
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
);
```

### Security & Privacy Rules
1. **Actor Authorization**: A candidate can only submit feedback for recommendations presented to their own user ID.
2. **Tenant Isolation**: When feedback is submitted within a recruiter or company context, `companyId` is populated and queried strictly within company boundaries.
3. **Idempotent Updates**: Resubmitting feedback for the same `(userId, category, targetId)` updates the existing record via `uk_rec_feedback_user_cat_target`.
4. **Bounded Comments**: Free-form reason strings are capped at 500 characters and sanitized before persistence.

---

## 4. API Contracts

### Submit Recommendation Feedback
```http
POST /api/v1/recommendations/feedback
Content-Type: application/json
Authorization: Bearer <jwt-token>

{
  "category": "JOBS",
  "targetId": 501,
  "feedbackType": "HELPFUL",
  "reason": "Accurate skill overlap with my Spring Boot background",
  "recommendationTrackingId": "TRK-987213"
}
```
Response:
```json
{
  "success": true,
  "message": "Recommendation feedback recorded successfully",
  "data": {
    "id": 145,
    "userId": 102,
    "category": "JOBS",
    "targetId": 501,
    "feedbackType": "HELPFUL",
    "reason": "Accurate skill overlap with my Spring Boot background",
    "trackingId": "TRK-987213",
    "active": true,
    "createdAt": "2026-10-31T17:30:00"
  }
}
```

### Report Incorrect Data
```http
POST /api/v1/recommendations/feedback
Content-Type: application/json
Authorization: Bearer <jwt-token>

{
  "category": "JOBS",
  "targetId": 502,
  "feedbackType": "INCORRECT_DATA",
  "reason": "Job requires Senior Go experience which is not on my profile"
}
```
This increments the `dataQualityFailuresCount` in Module 32 quality evaluations.

