# Module 51 — API Contracts & Specifications

All Candidate Application Planner endpoints are located under base path:
`/api/v1/candidates/planner`

Authentication: Bearer JWT token required (`@AuthenticationPrincipal UserPrincipal`). Role: Candidate (`ROLE_CANDIDATE` or authenticated user).

---

## 1. Dashboard & Entitlements

### `GET /api/v1/candidates/planner/dashboard`
Fetches a high-level overview of the candidate's active planning metrics.

**Response `200 OK`**:
```json
{
  "totalApplications": 12,
  "applicationsRequiringFollowUp": 3,
  "upcomingInterviewsCount": 2,
  "upcomingDeadlinesCount": 4,
  "overdueTasksCount": 1,
  "completedTasksCount": 8,
  "highPriorityApplicationsCount": 3,
  "upcomingRemindersCount": 5,
  "highPriorityApplications": [
    {
      "priorityId": 1,
      "applicationId": 101,
      "jobId": 201,
      "jobTitle": "Lead Backend Engineer",
      "companyName": "Acme Corp",
      "canonicalStatus": "INTERVIEWING",
      "priorityLevel": "URGENT",
      "targetDecisionDeadline": "2026-11-15T18:00:00Z",
      "personalNotes": "Final round completed. Expecting offer by Nov 15.",
      "updatedAt": "2026-10-29T10:00:00Z"
    }
  ],
  "upcomingInterviews": [
    {
      "interviewId": 301,
      "applicationId": 101,
      "jobTitle": "Lead Backend Engineer",
      "companyName": "Acme Corp",
      "round": "Technical Architecture",
      "scheduledAt": "2026-11-05T14:30:00Z",
      "status": "CONFIRMED",
      "preparationTasksCount": 2
    }
  ],
  "upcomingTasks": []
}
```

---

### `GET /api/v1/candidates/planner/entitlements`
Returns current subscription entitlements for planner functionality.

**Response `200 OK`**:
```json
{
  "tier": "FREE",
  "isAdvancedPlannerEnabled": false,
  "maxActiveTasks": 50,
  "activeTasksCount": 4,
  "remainingTaskCapacity": 46,
  "customReminderHoursAllowed": false,
  "upgradeUrl": "/app/user/settings/subscription.html"
}
```

---

## 2. Application Priority Endpoints

### `GET /api/v1/candidates/planner/priorities`
Returns all priorities set by the current candidate.

### `GET /api/v1/candidates/planner/priorities/{applicationId}`
Returns priority details for a specific application.

### `PUT /api/v1/candidates/planner/priorities/{applicationId}`
Sets or updates priority, deadline, and personal notes.

**Request Body**:
```json
{
  "priorityLevel": "URGENT",
  "targetDecisionDeadline": "2026-11-20T17:00:00Z",
  "personalNotes": "Top choice. Follow up if no update by Thursday."
}
```

### `DELETE /api/v1/candidates/planner/priorities/{applicationId}`
Removes custom priority, returning application to default implicit NORMAL priority.

---

## 3. Tasks & Deadlines Endpoints

### `GET /api/v1/candidates/planner/tasks`
Query parameters:
- `tab`: `all`, `pending`, `completed`, `overdue`, `urgent`
- `category`: `FOLLOW_UP`, `INTERVIEW_PREP`, `ASSESSMENT_DEADLINE`, `OFFER_REVIEW`, `NETWORKING`, `DOCUMENT_SUBMISSION`, `GENERAL`
- `priority`: `LOW`, `NORMAL`, `HIGH`, `URGENT`
- `applicationId`: filter by specific application
- `page`: zero-based page number (default 0)
- `size`: page size (default 20)

### `POST /api/v1/candidates/planner/tasks`
Creates a new personal planner task.

**Request Body**:
```json
{
  "title": "Review Distributed Caching prep for Round 2",
  "description": "Focus on Redis cluster failover, read replicas, and eviction policies.",
  "category": "INTERVIEW_PREP",
  "priority": "HIGH",
  "applicationId": 101,
  "interviewId": 301,
  "dueAt": "2026-11-05T10:00:00Z",
  "reminderOffsetHours": 2
}
```

### `GET /api/v1/candidates/planner/tasks/{id}`
Retrieves task details with all scheduled reminders.

### `PUT /api/v1/candidates/planner/tasks/{id}`
Updates task fields.

### `PATCH /api/v1/candidates/planner/tasks/{id}/complete`
Marks a task as completed (or reopened when `completed=false`). When completed, automatically cancels all pending reminders.

**Request Body**:
```json
{
  "completed": true
}
```

### `DELETE /api/v1/candidates/planner/tasks/{id}`
Deletes task and cascades deletion to reminders.

---

## 4. Reminders & Context

### `POST /api/v1/candidates/planner/tasks/{taskId}/reminders`
Schedules an additional reminder for a task.

**Request Body**:
```json
{
  "remindAt": "2026-11-04T12:00:00Z",
  "reminderType": "IN_APP"
}
```

### `DELETE /api/v1/candidates/planner/reminders/{reminderId}`
Cancels an individual reminder.

### `GET /api/v1/candidates/planner/context/applications`
Returns light context of candidate applications for task dropdowns.

### `GET /api/v1/candidates/planner/context/interviews`
Returns upcoming scheduled interviews for prep task linking.

