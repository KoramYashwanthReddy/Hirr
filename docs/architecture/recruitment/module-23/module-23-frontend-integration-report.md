# Module 23: Frontend Integration & Interviewer Experience Report

## 1. Overview

In compliance with HirrApp frontend guidelines (Vanilla JavaScript, zero node/npm build dependencies, direct browser Fetch API integration), Module 23 delivers a comprehensive client adapter:
- **Location**: `src/main/resources/static/app/recruiter/interview-evaluation.api.js`
- **Users**: Recruiters, Hiring Managers, Interviewers, and Company Administrators.

---

## 2. Client Adapter Capabilities

The `InterviewEvaluationApi` module provides asynchronous, promise-based API methods handling authentication headers (`Authorization: Bearer <token>`, `X-Company-Id`), payload serialization, and structured error propagation:

### 2.1 Scorecard Management Methods:
- `createScorecard(companyId, data)`: Creates new draft scorecard with criteria.
- `publishScorecard(companyId, id)`: Locks criteria and activates scorecard.
- `archiveScorecard(companyId, id)`: Deprecates scorecard.
- `listScorecards(companyId, status, roundType)`: Retrieves available scorecards.

### 2.2 Interview Evaluation Workflow Methods:
- `getScorecard(interviewId)`: Fetches the applicable scorecard for the interview session.
- `getMyEvaluation(interviewId)`: Retrieves current interviewer's draft or submitted evaluation.
- `saveDraft(interviewId, draftData)`: Non-blocking auto-save for evaluation progress.
- `submitEvaluation(interviewId, submissionData)`: Submits final locked evaluation.
- `reopenEvaluation(interviewId, interviewerId, reason)`: Reopens evaluation for audited revision.
- `getCompleteness(interviewId)`: Fetches panel completeness status and list of outstanding reviewers.
- `getSummary(interviewId)`: Retrieves aggregated score and consensus recommendation for hiring decision (blind review enforced).
- `listEvaluations(interviewId)`: Lists all submitted evaluations (blind review enforced).

---

## 3. UI Workspaces & Interaction Design

### 3.1 Interviewer Workspace Evaluation Drawer
- **Blind Review Enforced**: Interviewers see only candidate job profile, interview questions, and their own scorecard form until submitted. Peer evaluations remain hidden.
- **Criteria Guidance**: Expanding each competency displays anchor descriptions (1 to 5 scale definitions).
- **Evidence Field Validation**: Minimum character count indicator for mandatory written evidence (e.g., "18 / 20 characters entered").
- **Auto-Save Indicator**: Periodic background sync (`POST /draft`) with subtle "Draft saved" status.

### 3.2 Recruiter & Hiring Committee Panel
- Displays panel completion progress pill:
  - `NOT_EVALUATED` (Grey badge, 0/N submitted)
  - `PARTIALLY_EVALUATED` (Amber badge, e.g. 2/3 submitted, showing outstanding reviewer names)
  - `FULLY_EVALUATED` (Green badge, all submitted, consensus recommendation displayed)
- **"Reopen Scorecard"** action with required justification modal for audited adjustments.

