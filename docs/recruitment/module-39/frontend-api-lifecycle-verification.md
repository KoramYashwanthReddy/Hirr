# Frontend API Lifecycle Verification & REST Contracts

## 1. Overview

This document documents the REST API surface through which client applications (e.g. Next.js / React frontend dashboards, mobile apps, candidate portals) interact with recruitment lifecycle state machines.

---

## 2. Lifecycle Endpoints and HTTP Semantics

| Aggregate | Lifecycle Operation | HTTP Method | Endpoint URI | Success Code | Invalid Transition Code | DTO / Payload Contract |
| :--- | :--- | :---: | :--- | :---: | :---: | :--- |
| **Job Posting** | Publish Draft | `POST` | `/api/v1/recruitment/jobs/{id}/publish` | `200 OK` | `400 Bad Request` | None |
| **Job Posting** | Pause Job | `POST` | `/api/v1/recruitment/jobs/{id}/pause` | `200 OK` | `400 Bad Request` | None |
| **Job Posting** | Close Job | `POST` | `/api/v1/recruitment/jobs/{id}/close` | `200 OK` | `400 Bad Request` | None |
| **Job Posting** | Archive Job | `POST` | `/api/v1/recruitment/jobs/{id}/archive` | `200 OK` | `400 Bad Request` | None |
| **Application** | Progress Status | `POST` | `/api/v1/recruitment/applications/{id}/transition` | `200 OK` | `400 Bad Request` | `{"targetStatus": "SHORTLISTED"}` |
| **Application** | Reject Application | `POST` | `/api/v1/recruitment/applications/{id}/reject` | `200 OK` | `400 Bad Request` | `{"rejectionReason": "Insufficient experience"}` |
| **Application** | Candidate Withdraw | `POST` | `/api/v1/recruitment/applications/{id}/withdraw` | `200 OK` | `403 Forbidden` / `400 Bad Request` | `{"withdrawalReason": "Accepted another offer"}` |
| **Application** | Confirm Hired | `POST` | `/api/v1/recruitment/applications/{id}/hire` | `200 OK` | `403 Forbidden` / `400 Bad Request` | `{"notes": "Onboarding confirmed"}` |
| **Interview** | Schedule | `POST` | `/api/v1/recruitment/interviews` | `201 Created` | `400 Bad Request` | `InterviewScheduleRequest` |
| **Interview** | Reschedule | `PUT` | `/api/v1/recruitment/interviews/{id}/reschedule` | `200 OK` | `400 Bad Request` | `InterviewRescheduleRequest` |
| **Interview** | Submit Feedback | `POST` | `/api/v1/recruitment/interviews/{id}/feedback` | `200 OK` | `400 Bad Request` | `InterviewFeedbackRequest` |
| **Decision** | Approve / Reject | `POST` | `/api/v1/recruitment/decisions/{id}/approve` | `200 OK` | `403 Forbidden` / `400 Bad Request` | `{"notes": "Approved by engineering lead"}` |
| **Offer** | Create Draft | `POST` | `/api/v1/recruitment/offers` | `201 Created` | `400 Bad Request` | `JobOfferCreateRequest` |
| **Offer** | Submit Approval | `POST` | `/api/v1/recruitment/offers/{id}/submit-approval`| `200 OK` | `400 Bad Request` | None |
| **Offer** | Record Approval | `POST` | `/api/v1/recruitment/offers/{id}/approve` | `200 OK` | `403 Forbidden` / `400 Bad Request` | `JobOfferApprovalRequest` |
| **Offer** | Deliver to Candidate| `POST` | `/api/v1/recruitment/offers/{id}/deliver` | `200 OK` | `400 Bad Request` | `OfferDeliveryRequest` + Idempotency-Key |
| **Offer** | Candidate Respond | `POST` | `/api/v1/candidate/offers/{id}/respond` | `200 OK` | `400 Bad Request` | `CandidateOfferResponseRequest` |
| **Pre-Hire** | Initiate Checks | `POST` | `/api/v1/recruitment/pre-hire/{offerId}/initiate`| `201 Created` | `400 Bad Request` | Pre-hire configuration |
| **Pre-Hire** | Confirm Final Hire | `POST` | `/api/v1/recruitment/pre-hire/{workflowId}/confirm-hire`| `200 OK` | `403 Forbidden` / `400 Bad Request` | Admin approval payload |

---

## 3. Standardized Error Response Structure

When a state transition is rejected due to a business rule violation or invalid state progression, the API returns a structured RFC 7807 problem details object:

```json
{
  "timestamp": "2026-10-29T11:34:00.000Z",
  "status": 400,
  "error": "Bad Request",
  "exception": "InvalidApplicationStatusTransitionException",
  "message": "Cannot transition application from HIRED to UNDER_REVIEW: terminal state is immutable",
  "path": "/api/v1/recruitment/applications/123/transition",
  "correlationId": "3e648d84-e88c-4d89-97ab-fd7476373b0d"
}
```

