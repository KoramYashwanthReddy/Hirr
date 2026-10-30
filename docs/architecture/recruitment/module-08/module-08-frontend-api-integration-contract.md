# HirrApp Module 08 — Frontend API Integration Contract

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-frontend-api-integration-contract.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Frontend Integration Philosophy & Quality Mandates

HirrApp's frontend architecture is built on vanilla JavaScript modules (`ES6`), HTML5, and CSS3, interacting with backend services through `/js/core/api-client.js`.

To achieve enterprise-grade reliability, the frontend architecture establishes four strict quality mandates:
1. **Zero Silent Fallback Mocking:** Frontend API modules must NEVER intercept network or server errors and silently return hardcoded static data (such as the mocked candidates in `screening.api.js` or fake offers in `offers.api.js`). Errors must be propagated to UI notification components.
2. **Standard Unwrapping & Error Surfacing:** All API calls must route through `apiClient.request()` which automatically unwraps `ApiResponse<T>`, validates payload formats, and translates RFC 7807 problem details into user-friendly notifications.
3. **Optimistic Locking with Server Reconciliation:** In interactive UIs like the Recruiter Kanban board, client state transitions must be backed by server-validated optimistic version checks.
4. **Accessible Loading & Empty States:** Every asynchronous UI screen must provide explicit skeleton placeholders during network transit and structured empty-state views when collections contain zero records.

---

## 2. Workspace Integration Contracts

### 2.1 Recruiter Workspace (`/app/recruiter/`)

#### 2.1.1 Kanban Pipeline Board (`pipeline/pipeline.js` & `pipeline.api.js`)
- **Initial Load:**
  - Calls: `GET /api/v1/applications/pipeline/board?jobId={jobId}`
  - State: Renders column skeletons while loading. On completion, mounts candidate cards grouped by stage (`SCREENING`, `INTERVIEWING`, `OFFER_PENDING`, etc.).
  - Card Data Contract: Must preserve and store `card.dataset.version = application.version`.
- **Drag-and-Drop Stage Transition:**
  - Action: Recruiter drags candidate card to a new column.
  - Optimistic Update: Card moves to destination column immediately; a subtle loading pulse appears on the card.
  - API Dispatch: `POST /api/v1/applications/pipeline/move` with body:
    ```json
    {
      "applicationId": 1042,
      "toStage": "INTERVIEWING",
      "expectedVersion": 3,
      "reason": "Passed screening assessment"
    }
    ```
  - Success (HTTP 200): Remove pulse, update card version to `response.data.version` (e.g. `4`), play subtle confirmation sound.
  - Error (HTTP 409 Conflict): Snap card back to source column; display interactive modal:
    > *"Candidate status was modified by Sarah Jenkins. Board refreshed to show latest status."*
    Re-fetch column state via `GET /api/v1/applications/pipeline/board`.
  - Error (HTTP 400 Bad Request): Snap card back; display toast: *"Invalid stage transition from WITHDRAWN to INTERVIEWING."*

#### 2.1.2 Screening Queue (`screening/screening.js` & `screening.api.js`)
- **Fixing Audit Defect:** Remove static array catch block (`Rahul Kumar`, `Sneha Reddy`).
- **Target Flow:**
  - Calls: `GET /api/v1/recruitment/screening/queue?page=0&size=20`.
  - Empty State: Display "No pending screening assessments for selected job filters."
  - Submission: `POST /api/v1/recruitment/screening/assessments`. On success, remove item from table with slide-out animation and show success toast.

#### 2.1.3 Offers Management (`offers/offers.js` & `offers.api.js`)
- **Fixing Audit Defect:** Remove hardcoded mock offers (`off-101`, `off-102`, `off-103`).
- **Target Flow:**
  - Calls: `GET /api/v1/offers?page=0&size=20`.
  - Generation: Form submits to `POST /api/v1/offers` with monetary precision (`baseSalary: "125000.00"`, `currency: "USD"`).

---

### 2.2 Interviewer Workspace (`/app/interviewer/`)

#### 2.2.1 Upcoming Interviews & Past Feedback (`interviews/interviews.js`)
- **Load Flow:**
  - Calls: `GET /api/v1/interviewer/interviews?filter={UPCOMING|PENDING_FEEDBACK|COMPLETED}`
  - Shows clear badges indicating interview round (`TECHNICAL_ROUND_1`, `SYSTEM_DESIGN`), meeting links, and candidate resume link.

#### 2.2.2 Scorecard & Draft Auto-Save (`evaluation-form/evaluation-form.js`)
- **Initialization:**
  - Calls concurrently: `GET /api/v1/interviews/{id}` and `GET /api/v1/interviewer/evaluations/{id}/draft`.
  - If draft exists, pre-fills rubric sliders and text areas; shows banner: *"Draft restored from 10:14 AM"*.
- **Auto-Save Routine:**
  - Debounced (every 3 seconds of typing): Dispatches `PUT /api/v1/interviewer/evaluations/{id}/draft`.
  - Topbar indicator updates from *"Saving..."* to *"Saved to cloud"*.
- **Final Submission:**
  - Submits `POST /api/v1/interviews/{id}/evaluations`.
  - Disables form inputs, displays full-page celebration / completion confirmation, redirects to Interviewer Dashboard after 2 seconds.

---

### 2.3 Hiring Manager Workspace (`/app/hiring-manager/`)

#### 2.3.1 Application Review & Decision (`applications/applications.js`)
- **Load Flow:**
  - Calls `GET /api/v1/hiring-manager/applications`. Displays candidate profile, consolidated interviewer scorecards, and AI screening recommendations.
- **Decision Submission:**
  - Replaces legacy buggy `PUT /api/hiring-manager/applications/{id}/decision` with canonical:
    `POST /api/v1/recruitment/decisions`
  - Passes `expectedVersion` to prevent conflicting approvals.

---

### 2.4 Candidate Portal (`/app/user/`)

#### 2.4.1 Sanitized Application Tracker (`my-applications.js`)
- **Data Privacy Guarantee:**
  - Calls `GET /api/v1/candidate/applications`.
  - Uses sanitized candidate DTO. Never displays interviewer scorecard breakdown, internal recruiter comments, or salary bands.
- **Stage Display Mapping:**
  | Backend Status | Candidate User-Facing Stage Label | Progress Bar % |
  | :--- | :--- | :--- |
  | `SUBMITTED` | Application Submitted | 20% |
  | `SCREENING` | Profile Under Review | 40% |
  | `INTERVIEWING` | Interviews in Progress | 60% |
  | `OFFER_PENDING`, `OFFER_ACCEPTED` | Offer Stage | 90% |
  | `HIRED` | Hired & Welcome Aboard! | 100% |
  | `REJECTED`, `ARCHIVED` | Application Closed | 100% (Neutral Gray) |
  | `WITHDRAWN` | Withdrawn by Candidate | 100% (Neutral Gray) |

#### 2.4.2 Offer Response Modal (`offers/offer-view.js`)
- **Review:** Displays offer compensation breakdown, start date, expiration timer.
- **Response:** Candidate selects `ACCEPT` (with drawn digital signature) or `DECLINE`. Submits to `POST /api/v1/candidate/offers/{id}/respond`.

---

## 3. Network Resilience & Session Lifecycle Management

1. **Session Expiration (HTTP 401):**
   - The global `apiClient` detects HTTP 401.
   - Clears JWT from `localStorage` / `sessionStorage`.
   - Saves current path to `sessionStorage.setItem('redirect_after_login', window.location.pathname)`.
   - Navigates smoothly to `/login.html?expired=true`.
2. **Offline Detection:**
   - Window listens to `window.addEventListener('offline', ...)` and `online`.
   - Displays persistent amber banner: *"You are currently offline. Actions will be queued."*
   - Disables state-mutating buttons (Drag-and-Drop, Decision Submit) to prevent data loss.
3. **Automatic Retry for Safe Idempotent Operations:**
   - For `GET` requests encountering `503 Service Unavailable` or `504 Gateway Timeout`, `apiClient` performs up to 2 retries with a 1-second delay before displaying an error banner.
   - Non-idempotent `POST` requests without an `Idempotency-Key` are never automatically retried to avoid duplicate orders or emails.

---

**Next Artifact:** `module-08-api-security-and-authorization-matrix.md`

