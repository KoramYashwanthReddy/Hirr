# Module 55 — Collaborative Hiring Calibration REST API Specification

**Base URI:** `/api/v1/recruiter/calibration/{companyId}`  
**Authentication:** Bearer JWT in `Authorization` header  
**Permissions:** Requires active membership with `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, or `INTERVIEWER` role.

---

### 1. Workspaces

#### `GET /api/v1/recruiter/calibration/{companyId}/applications/{applicationId}`
Retrieves or auto-initializes the calibration workspace for a specific candidate application.
- **Response 200 OK:** `CalibrationWorkspaceDto`
- **Blind Screening:** If active, masks candidate name and email snapshot.

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}`
Retrieves workspace by workspace ID.
- **Response 200 OK:** `CalibrationWorkspaceDto`

#### `GET /api/v1/recruiter/calibration/{companyId}/applications`
Lists active candidate applications eligible for calibration.
- **Response 200 OK:** `List<CalibrationWorkspaceDto>`

---

### 2. Scorecard Comparison Matrix & Reviewer Progress

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/matrix`
Returns the side-by-side scorecard comparison matrix across interview rounds, calculating deterministic scoring variances and criterion verdicts.
- **Response 200 OK:** `EvaluationComparisonMatrixDto`

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/reviewers`
Returns progress and recommendation states for all assigned interviewers.
- **Response 200 OK:** `List<ReviewerProgressDto>`

---

### 3. Structured Discussions

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/topics`
Lists all discussion topics and nested comments for this workspace.
- **Response 200 OK:** `List<DiscussionTopicDto>`

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/topics`
Creates a new discussion topic.
- **Request Body:**
  ```json
  {
    "topicType": "CRITERION_DISPARITY",
    "criterionName": "System Design",
    "title": "Discrepancy on Concurrency Trade-offs",
    "description": "Examine differing scores between Round 1 and Round 2."
  }
  ```
- **Response 200 OK:** `DiscussionTopicDto`

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/topics/{topicId}/comments`
Appends a discussion comment with an agreement stance.
- **Request Body:**
  ```json
  {
    "content": "Candidate demonstrated clear understanding of optimistic locking in Round 2.",
    "agreement": "AGREE"
  }
  ```
- **Response 200 OK:** `DiscussionCommentDto`

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/topics/{topicId}/resolve`
Resolves a discussion topic.
- **Request Body:**
  ```json
  {
    "resolutionSummary": "Committee aligned that candidate meets L5 standard for distributed design."
  }
  ```
- **Response 200 OK:** `DiscussionTopicDto`

---

### 4. Action Items

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/action-items`
Lists all action items.
- **Response 200 OK:** `List<ActionItemDto>`

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/action-items`
Creates a calibration action item.
- **Request Body:**
  ```json
  {
    "description": "Perform reference check on candidate's technical leadership.",
    "assignedToUserId": 14,
    "dueDate": "2026-11-05"
  }
  ```
- **Response 200 OK:** `ActionItemDto`

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/action-items/{actionId}/resolve`
Marks an action item as resolved.
- **Request Body:**
  ```json
  {
    "resolutionNotes": "Reference verified strong cross-functional communication and delivery."
  }
  ```
- **Response 200 OK:** `ActionItemDto`

---

### 5. Consensus & Decision Readiness

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/consensus`
Records or updates the hiring committee's consensus decision. Persists an immutable revision into history.
- **Request Body:**
  ```json
  {
    "consensusOutcome": "HIRE",
    "summaryRationale": "Panel aligned that candidate exceeds technical bar and fits team culture.",
    "keyStrengths": "System design, concurrency, clean code",
    "primaryConcerns": "Limited experience with Kubernetes (trainable)",
    "conditions": "Offer at Senior Engineer level"
  }
  ```
- **Response 200 OK:** `CalibrationWorkspaceDto`

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/consensus-history`
Returns chronological revision snapshots of past consensus decisions.
- **Response 200 OK:** `List<ConsensusHistoryDto>`

#### `GET /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/readiness`
Evaluates decision readiness guardrails and returns any active blockers.
- **Response 200 OK:** `DecisionReadinessDto`

#### `POST /api/v1/recruiter/calibration/{companyId}/workspaces/{workspaceId}/submit-official-decision`
Submits the calibrated consensus decision to Module 24 (`HiringDecisionEngine`).
- **Response 200 OK:** `HiringDecisionDto`
