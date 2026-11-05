# HirrApp — Module 07 Deliverable 8: Frontend & API State Contract

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 8 — Frontend & API State Contract
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Frontend Architect, API Contracts Lead
- **Status:** APPROVED / CANONICAL FRONTEND-API STATE CONTRACT

### Executive Overview
This document specifies the contract between backend recruitment state machines and client-facing web applications. 

**Foundational Architectural Principle:**
**The Frontend Proposes; the Backend Authorizes and Decides.**
While the client-side UI (Vanilla ES6 JavaScript in `src/main/resources/static/app/`) dynamically disables buttons and hides unauthorized options to provide a responsive user experience, the frontend is strictly treated as an untrusted rendering layer. All business state transitions, permission gates, tenant boundaries, and concurrency checks are enforced authoritatively on the server.

---

## 2. Canonical Status Presentation & UI Tokens

| Canonical Status | UI Display Label | Badge Background | Badge Text | ARIA Accessibility State | User Visibility |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`APPLIED`** | Submitted | `#EEF2FF` (Indigo 50) | `#4338CA` (Indigo 700) | `aria-label="Application Submitted"` | Candidate, Recruiter, Admin |
| **`SCREENING`** | Under Review | `#EFF6FF` (Blue 50) | `#1D4ED8` (Blue 700) | `aria-label="Under Screening Review"` | Candidate, Recruiter, HM |
| **`SHORTLISTED`** | Shortlisted | `#F0FDF4` (Green 50) | `#15803D` (Green 700) | `aria-label="Candidate Shortlisted"` | Recruiter, HM |
| **`INTERVIEW`** | Interviewing | `#F5F3FF` (Purple 50) | `#6D28D9` (Purple 700) | `aria-label="Interviews Scheduled"` | Candidate, Interviewer, Recruiter, HM |
| **`OFFER`** | Offer Extended | `#FEF3C7` (Amber 100) | `#B45309` (Amber 700) | `aria-label="Formal Offer Pending Response"`| Candidate, Recruiter, HM, Exec |
| **`HIRED`** | Hired | `#ECFDF5` (Emerald 50)| `#047857` (Emerald 700) | `aria-label="Hired - Final"` | Candidate, Recruiter, HM, Company Admin |
| **`REJECTED`** | Not Moving Forward| `#FEF2F2` (Red 50) | `#B91C1C` (Red 700) | `aria-label="Application Rejected"` | Candidate, Recruiter, HM |
| **`WITHDRAWN`** | Withdrawn | `#F3F4F6` (Gray 100) | `#4B5563` (Gray 700) | `aria-label="Application Withdrawn by Candidate"`| Candidate, Recruiter |

---

## 3. Role-Based Action Availability Matrix

| Application State | Recruiter Workspace Actions | Interviewer Workspace Actions | Hiring Manager Actions | Candidate Workspace Actions |
| :--- | :--- | :--- | :--- | :--- |
| **`APPLIED`** | Advance to Screening, Reject, Assign Recruiter | None (Hidden) | View Profile | Withdraw Application |
| **`SCREENING`** | Open Screening Rubric, Shortlist, Reject | None (Hidden) | View Screening Score | Withdraw Application |
| **`SHORTLISTED`** | Schedule Interview Round, Reject | None (Hidden) | View Shortlist | Withdraw Application |
| **`INTERVIEW`** | Reschedule, Cancel, View Interview Feedback | Submit / Edit Draft Scorecard, View My Rounds | View Aggregated Feedback, Request Decision Review | View Scheduled Date, Download .ics, Withdraw |
| **`OFFER`** | Draft Offer, Submit for Comp Approval, Revoke | None (Hidden) | Review Offer Package | View Offer Letter, Accept Offer, Request Negotiation, Withdraw |
| **`HIRED`** | View Final Onboarding Record (All actions disabled)| None (Read-only) | View Final Record (Disabled) | View Welcome & Onboarding Status (Disabled) |
| **`REJECTED`** | View Rejection Reason & Cooldown (All disabled) | None (Read-only) | View Reason (Disabled) | View Polite Status (Reapplication Countdown) |
| **`WITHDRAWN`** | View Withdrawal Timestamp (All disabled) | None (Read-only) | View Withdrawal (Disabled) | Reapply (if job is open and active) |

---

## 4. Structured Error Response Contracts

When a client attempts an unauthorized, invalid, or conflicting state transition, the API returns standardized RFC 7807 problem details:

### 4.1 Invalid State Transition (HTTP 422)
```json
{
  "status": 422,
  "error": "ILLEGAL_STATE_TRANSITION",
  "message": "Cannot jump from APPLIED directly to HIRED. Mandatory lifecycle steps required.",
  "applicationId": 10482,
  "currentState": "APPLIED",
  "requestedState": "HIRED",
  "timestamp": "2026-10-29T10:15:30Z"
}
```

### 4.2 Optimistic Concurrency Conflict (HTTP 409)
```json
{
  "status": 409,
  "error": "CONFLICT",
  "message": "The candidate application was updated by another user. Please refresh.",
  "applicationId": 10482,
  "currentVersion": 3,
  "timestamp": "2026-10-29T10:15:30Z"
}
```

### 4.3 Precondition Failed — Pre-Hire Clearance Missing (HTTP 412)
```json
{
  "status": 412,
  "error": "PRECONDITION_FAILED",
  "message": "Pre-hire verification is not cleared. Candidate cannot be marked HIRED.",
  "applicationId": 10482,
  "preHireStatus": "PENDING_BACKGROUND_CHECK",
  "timestamp": "2026-10-29T10:15:30Z"
}
```

### 4.4 Offer Expired (HTTP 410 Gone)
```json
{
  "status": 410,
  "error": "OFFER_EXPIRED",
  "message": "This offer expired on 2026-10-28T00:00:00Z and can no longer be accepted.",
  "offerId": 482,
  "timestamp": "2026-10-29T10:15:30Z"
}
```

---

## 5. Client-Side Stale State Reconciliation
1. **Auto-Polling & Sockets:** The recruiter Kanban board subscribes to WebSocket topic `/topic/pipeline/{jobId}`. When a peer recruiter shifts a card, the client DOM moves the card automatically.
2. **Graceful Conflict Handling:** If a recruiter drags a card based on stale UI data, the backend returns HTTP 409 Conflict with the updated entity snapshot. The client JavaScript intercepts the 409, snaps the card back to its authoritative column, and displays a non-blocking toast: *"Candidate status was updated by Sarah (HR). Kanban refreshed."*
