# INTERVIEW API AND EVENT CONTRACTS

**Module:** 32 of 50 — Interview Service Foundation, Lifecycle & Evaluation  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. REST API Endpoints (`/api/v1/interviews`)

| Method | Path | Allowed Roles | Description |
|:---|:---|:---|:---|
| `POST` | `/api/v1/interviews` | `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Schedule a new interview |
| `GET` | `/api/v1/interviews/{id}` | All authenticated (tenant guarded) | Get interview details with participants |
| `GET` | `/api/v1/interviews` | All authenticated (tenant guarded) | Search/filter interviews with pagination |
| `PATCH`| `/api/v1/interviews/{id}` | `RECRUITER`, `COMPANY_ADMIN` | Update interview details |
| `POST` | `/api/v1/interviews/{id}/confirm` | `RECRUITER`, `COMPANY_ADMIN` | Confirm interview |
| `POST` | `/api/v1/interviews/{id}/reschedule` | `RECRUITER`, `COMPANY_ADMIN` | Reschedule interview |
| `POST` | `/api/v1/interviews/{id}/start` | `RECRUITER`, `COMPANY_ADMIN`, `INTERVIEWER` | Mark interview as IN_PROGRESS |
| `POST` | `/api/v1/interviews/{id}/complete`| `RECRUITER`, `COMPANY_ADMIN`, `INTERVIEWER` | Mark interview as COMPLETED |
| `POST` | `/api/v1/interviews/{id}/cancel` | `RECRUITER`, `COMPANY_ADMIN` | Cancel interview with reason |
| `POST` | `/api/v1/interviews/{id}/no-show` | `RECRUITER`, `COMPANY_ADMIN` | Mark candidate as NO_SHOW |
| `POST` | `/api/v1/interviews/{id}/participants` | `RECRUITER`, `COMPANY_ADMIN` | Assign interviewer/participant |
| `DELETE`| `/api/v1/interviews/{id}/participants/{userId}` | `RECRUITER`, `COMPANY_ADMIN` | Remove participant |
| `POST` | `/api/v1/interviews/{id}/evaluations` | Assigned `INTERVIEWER`, `RECRUITER` | Submit interview evaluation scorecard |
| `GET` | `/api/v1/interviews/{id}/evaluations` | Enterprise Roles (Candidates blocked) | List evaluations for interview |
| `GET` | `/api/v1/interviews/{id}/status-history` | All authenticated (tenant guarded) | Retrieve state transition audit trail |
| `GET` | `/api/v1/interviews/summary` | Enterprise Roles | Retrieve summary metrics for company |
| `GET` | `/internal/v1/interviews/{id}` | `INTERNAL_SERVICE` | Internal S2S interview retrieval |

---

## 2. Kafka Event Contracts

### A. `interview.scheduled.v1`
```json
{
  "eventId": "uuid-v4",
  "eventType": "interview.scheduled.v1",
  "aggregateId": "101",
  "occurredAt": "2026-10-25T01:00:00Z",
  "payload": {
    "interviewId": 101,
    "companyId": 100,
    "applicationId": 1001,
    "candidateId": 501,
    "scheduledAt": "2026-10-28T14:00:00Z",
    "round": "TECHNICAL_ROUND_1",
    "status": "SCHEDULED"
  }
}
```

### B. `interview.feedback_submitted.v1`
```json
{
  "eventId": "uuid-v4",
  "eventType": "interview.feedback_submitted.v1",
  "aggregateId": "101",
  "occurredAt": "2026-10-25T01:00:00Z",
  "payload": {
    "interviewId": 101,
    "evaluationId": 201,
    "interviewerId": 601,
    "recommendation": "STRONG_HIRE",
    "overallScore": "4.5"
  }
}
```\n