# Notification Recipient Feedback Contract

## 1. Executive Summary

This document specifies the recipient feedback model, API contract, and governance rules implemented in **Module 32** for the HirrApp Notification and Email Microservices architecture. It allows authenticated recipients to provide qualitative signals regarding received notifications while guaranteeing privacy, tenant isolation, and strict separation from deterministic policy rules.

---

## 2. API Contract

### 2.1 Submit Feedback
- **Endpoint**: `POST /api/v1/notifications/{id}/feedback`
- **Security**: Authenticated user. User must own the target notification (`notification.userId == authentication.userId`).
- **Request Body**:
```json
{
  "feedbackType": "HELPFUL",
  "comment": "Accurate and timely interview confirmation."
}
```

### Supported Feedback Categories (`FeedbackType`):
- `HELPFUL`: Notification was timely, actionable, or useful.
- `UNHELPFUL`: Notification lacked context or was not useful.
- `IRRELEVANT`: Notification content did not apply to the recipient's role or stage.
- `UNWANTED`: Recipient would have preferred not to receive this notification.

### 2.2 Retrieve Feedback
- **Endpoint**: `GET /api/v1/notifications/{id}/feedback`
- **Security**: Authenticated user. User must own the target notification.
- **Response**:
```json
{
  "success": true,
  "message": "Notification feedback retrieved successfully",
  "data": {
    "id": 42,
    "notificationId": 1001,
    "tenantId": 501,
    "userId": 2002,
    "feedbackType": "HELPFUL",
    "comment": "Accurate and timely interview confirmation.",
    "status": "SUBMITTED",
    "createdAt": "2026-10-31T22:30:00",
    "updatedAt": "2026-10-31T22:30:00"
  }
}
```

---

## 3. Feedback Invariants & Policy Boundaries

1. **Strict Idempotency**:
   - The table `notification_feedbacks` enforces a unique constraint on `(notification_id, user_id)`.
   - Submitting feedback again for the same notification updates the existing rating and timestamp, preventing spamming or artificial vote inflation.
2. **Comment Validation & Sanitization**:
   - Comments are capped at 500 characters.
   - Comments pass through `NotificationConsentPolicyEvaluator.sanitizeSensitiveContent` to strip malicious markup or unescaped injection strings.
3. **No Automatic Policy Mutation**:
   - Recipient feedback **does not** automatically alter subscription entitlements, commercial plan quotas, or notification delivery priorities.
   - Negative feedback does not automatically suppress future notifications; adjustments require explicit preference changes by the user or administrative rule updates.
4. **Tenant Isolation**:
   - Feedback records are bound to `tenant_id`.
   - Users cannot submit or view feedback across tenant boundaries.

