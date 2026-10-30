# Module 52 — API Contracts & Specifications

All Candidate Interview Preparation endpoints are under base path:
`/api/v1/candidates/interview-prep`

Authentication: Bearer JWT token required (`@AuthenticationPrincipal UserPrincipal`). Role: Authenticated candidate user.

---

## 1. Dashboard & Entitlements

### `GET /api/v1/candidates/interview-prep/dashboard`
Returns high-level preparation metrics, upcoming interviews, active plans, and featured guides.

**Response `200 OK`**:
```json
{
  "totalActivePlans": 3,
  "completedPlansCount": 2,
  "totalChecklistItems": 15,
  "completedChecklistItems": 9,
  "pendingChecklistItems": 6,
  "overallCompletionPercentage": 60,
  "totalPracticeMinutes": 180,
  "totalPracticeHours": 3.0,
  "totalPracticeSessionsCount": 4,
  "upcomingInterviewsRequiringPrepCount": 1,
  "activePlans": [],
  "upcomingInterviews": [],
  "featuredResources": []
}
```

---

### `GET /api/v1/candidates/interview-prep/entitlements`
Returns feature access and quota limits for the candidate's current plan.

**Response `200 OK`**:
```json
{
  "tier": "FREE",
  "isAdvancedPrepEnabled": false,
  "maxActivePlans": 10,
  "activePlansCount": 3,
  "remainingPlanCapacity": 7,
  "customTemplatesAllowed": false,
  "bookmarkingAllowed": false,
  "upgradeUrl": "/app/user/settings/subscription.html"
}
```

---

## 2. Preparation Plans

### `GET /api/v1/candidates/interview-prep/plans`
Query parameters:
- `status`: `NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`, `ARCHIVED`
- `page`: default `0`
- `size`: default `20`

### `POST /api/v1/candidates/interview-prep/plans`
Creates a new preparation plan.

**Request Body**:
```json
{
  "title": "System Design & Distributed Architecture Prep",
  "description": "Prepare for Round 2 technical architecture evaluation",
  "priority": "HIGH",
  "applicationId": 201,
  "interviewId": 301,
  "targetCompletionDate": "2026-11-10T18:00:00Z",
  "initialItems": [
    {
      "title": "Review Rate Limiting Algorithms (Token Bucket, Leaky Bucket)",
      "category": "TECHNICAL"
    }
  ]
}
```

### `GET /api/v1/candidates/interview-prep/plans/{id}`
Returns plan details, including checklist items and calculated completion percentage.

### `PUT /api/v1/candidates/interview-prep/plans/{id}`
Updates plan metadata, priority, description, or target date.

### `PATCH /api/v1/candidates/interview-prep/plans/{id}/complete?completed=true`
Marks plan completed or reopens it.

### `POST /api/v1/candidates/interview-prep/plans/{id}/duplicate`
Clones plan and all checklist items into a new active plan.

### `DELETE /api/v1/candidates/interview-prep/plans/{id}`
Deletes plan and cascades deletion to checklist items and associated notes.

---

## 3. Checklist Items

### `POST /api/v1/candidates/interview-prep/plans/{planId}/items`
Adds a new checklist item to a plan.

**Request Body**:
```json
{
  "title": "Prepare 3 questions about technical debt and on-call rotation",
  "category": "QUESTIONS_FOR_INTERVIEWER",
  "dueDate": "2026-11-09T12:00:00Z",
  "displayOrder": 1
}
```

### `PUT /api/v1/candidates/interview-prep/items/{itemId}`
Updates checklist item title, completion status, category, or order.

### `DELETE /api/v1/candidates/interview-prep/items/{itemId}`
Removes a checklist item.

---

## 4. Resource Library & Bookmarks

### `GET /api/v1/candidates/interview-prep/resources`
Query parameters:
- `category`: `TECHNICAL_PREPARATION`, `BEHAVIORAL_PREPARATION`, `COMPANY_RESEARCH`, `QUESTIONS_FOR_INTERVIEWER`, `COMMUNICATION_AND_PRESENTATION`, `INTERVIEW_ETIQUETTE`, `GENERAL`
- `resourceType`: `ARTICLE`, `EXTERNAL_LINK`, `DOCUMENT_GUIDE`, `CHECKLIST_TEMPLATE`
- `search`: search query keyword
- `page`: default `0`
- `size`: default `15`

### `POST /api/v1/candidates/interview-prep/resources/{resourceId}/bookmark?bookmark=true`
Bookmarks or removes bookmark on a guide (Pro/Enterprise tier only).

---

## 5. Practice Session Tracker

### `POST /api/v1/candidates/interview-prep/practice-sessions`
Logs a manual practice session.

**Request Body**:
```json
{
  "title": "Sliding Window and Dynamic Programming Drills",
  "practiceCategory": "CODING_PRACTICE",
  "durationMinutes": 45,
  "topicsPracticed": "Sliding window median, Coin change problem",
  "personalReflection": "Solved 2/3 problems cleanly. Need to review edge cases for empty subarrays.",
  "selfReportedConfidence": "MEDIUM"
}
```

### `GET /api/v1/candidates/interview-prep/practice-sessions`
Returns paginated list of logged practice sessions.

### `GET /api/v1/candidates/interview-prep/practice-sessions/summary`
Returns total sessions, total hours, and category breakdown.

### `DELETE /api/v1/candidates/interview-prep/practice-sessions/{id}`
Deletes practice session log entry.

---

## 6. Confidential Notes

### `GET /api/v1/candidates/interview-prep/notes`
Query parameters: `planId`, `interviewId`, `applicationId`.

### `POST /api/v1/candidates/interview-prep/notes`
Creates a private candidate note.

### `PUT /api/v1/candidates/interview-prep/notes/{id}`
Updates private note content.

### `DELETE /api/v1/candidates/interview-prep/notes/{id}`
Deletes private note.

---

## 7. Preparation Templates

### `GET /api/v1/candidates/interview-prep/templates`
Returns all available system and custom templates.

### `POST /api/v1/candidates/interview-prep/templates/apply`
Applies a template to generate a new prep plan with populated checklist items.

