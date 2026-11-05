# Module 23: REST API Contracts & Endpoint Specifications

## 1. Overview

Module 23 exposes RESTful endpoints for:
1. **Scorecard Lifecycle Management**: `/api/v1/scorecards/**` (recruiter/admin actions for creating, editing, publishing, and archiving scorecards).
2. **Interview Evaluation & Feedback Workflow**: `/api/v1/interviews/{interviewId}/evaluations/**` (interviewer evaluation, draft auto-save, submission, completeness, reopening, and committee summary).

---

## 2. Endpoint Index

| Method | Path | Auth / Role | Description |
|:---|:---|:---|:---|
| `POST` | `/api/v1/scorecards` | Recruiter, Company Admin | Create draft scorecard with criteria rubric |
| `PUT` | `/api/v1/scorecards/{id}` | Recruiter, Company Admin | Update criteria and metadata on draft scorecard |
| `POST` | `/api/v1/scorecards/{id}/publish` | Recruiter, Company Admin | Publish draft scorecard (locks criteria) |
| `POST` | `/api/v1/scorecards/{id}/archive` | Recruiter, Company Admin | Archive active scorecard |
| `GET` | `/api/v1/scorecards/{id}` | Company Member, Admin | Get scorecard details with criteria |
| `GET` | `/api/v1/scorecards` | Company Member, Admin | List scorecards for tenant |
| `GET` | `/api/v1/interviews/{id}/evaluations/scorecard` | Assigned Panelist, Recruiter | Get applicable scorecard for interview |
| `GET` | `/api/v1/interviews/{id}/evaluations/my` | Assigned Panelist | Get current user's draft or submitted evaluation |
| `POST` | `/api/v1/interviews/{id}/evaluations/draft` | Assigned Panelist | Save evaluation progress as draft |
| `POST` | `/api/v1/interviews/{id}/evaluations/submit` | Assigned Panelist | Submit final structured evaluation |
| `POST` | `/api/v1/interviews/{id}/evaluations/{interviewerId}/reopen` | Recruiter, Admin | Reopen locked evaluation with mandatory reason |
| `GET` | `/api/v1/interviews/{id}/evaluations/completeness` | Recruiter, Admin, Panel | Get evaluation panel completeness status |
| `GET` | `/api/v1/interviews/{id}/evaluations/summary` | Recruiter, Admin, Panel | Get aggregate summary for Module 24 (blind review enforced) |
| `GET` | `/api/v1/interviews/{id}/evaluations` | Recruiter, Admin, Panel | List submitted evaluations (blind review enforced) |

---

## 3. Sample Payloads

### 3.1 Create Draft Scorecard
- **URL**: `POST /api/v1/scorecards`
- **Request Body**:
```json
{
  "title": "Senior Distributed Systems Scorecard",
  "description": "Rubric for evaluating distributed systems and concurrency",
  "roundType": "SYSTEM_DESIGN",
  "criteria": [
    {
      "category": "SYSTEM_DESIGN",
      "name": "Data Partitioning & Replication",
      "description": "Evaluates horizontal sharding, consensus, and CAP trade-offs",
      "ratingScaleMin": 1,
      "ratingScaleMax": 5,
      "evaluationGuidance": "1=No knowledge, 3=Understands standard sharding, 5=Deep consensus knowledge",
      "isRequired": true,
      "requiresWrittenEvidence": true,
      "minEvidenceLength": 20,
      "sequenceOrder": 1,
      "weight": 1.50
    }
  ]
}
```

### 3.2 Submit Final Evaluation
- **URL**: `POST /api/v1/interviews/{interviewId}/evaluations/submit`
- **Request Body**:
```json
{
  "scorecardId": 12,
  "scorecardVersion": 1,
  "criterionResponses": [
    {
      "criterionId": 101,
      "score": 5,
      "evidence": "Candidate accurately designed Raft consensus leader election and heartbeats",
      "strengths": "Exceptional concurrency grasp",
      "concerns": "None"
    }
  ],
  "recommendation": "STRONG_HIRE",
  "feedback": "Strongest system design candidate interviewed this quarter",
  "strengths": "Deep knowledge of distributed systems",
  "weaknessesOrConcerns": "None"
}
```
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Interview evaluation submitted successfully",
  "data": {
    "id": 45,
    "interviewId": 10,
    "interviewerId": 2,
    "interviewerName": "Alice Engineer",
    "status": "SUBMITTED",
    "isLocked": true,
    "overallScore": 5.0,
    "recommendation": "STRONG_HIRE",
    "submittedAt": "2026-10-29T10:30:00Z"
  }
}
```

