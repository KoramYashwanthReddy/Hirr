# Module 24 — API Contract Specification

All endpoints are hosted at `/api/v1/recruitment/decisions` (with legacy compatibility for `/api/recruitment/decisions`).
Authentication via Bearer JWT is mandatory. Roles permitted: `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`. Candidates (`ROLE_USER`) are strictly forbidden (403).

---

## Endpoint Summary

| Method | Endpoint | Description | Permitted Roles |
|---|---|---|---|
| `GET` | `/eligibility?applicationId={id}` | Evaluate decision eligibility and warnings. | Recruiter, Manager, Admin |
| `POST` | `/draft` | Save a decision draft. | Recruiter, Manager, Admin |
| `POST` | `/` | Submit a formal hiring decision. | Recruiter, Manager, Admin |
| `POST` | `/{id}/approve` | Approve a decision (advances to OFFER). | Company Owner, Admin |
| `POST` | `/{id}/reject` | Reject a decision request. | Company Owner, Admin |
| `POST` | `/{id}/return` | Return decision for revision. | Company Owner, Admin |
| `POST` | `/{id}/supersede` | Revise/supersede a decision. | Recruiter, Manager, Admin |
| `POST` | `/{id}/override` | Executive decision override. | Company Owner, Admin |
| `GET` | `/{id}` | Get decision by ID. | Recruiter, Manager, Admin |
| `GET` | `/{id}/history` | Get decision action audit history. | Recruiter, Manager, Admin |
| `GET` | `/pending` | List pending decisions awaiting approval. | Recruiter, Manager, Admin |
| `GET` | `/applications/{appId}` | Get active decision for application. | Recruiter, Manager, Admin |
| `GET` | `/offer-eligibility/{appId}` | Module 25 offer eligibility contract. | Recruiter, Manager, Admin |
| `GET` | `/` | List decisions (paginated). | Recruiter, Manager, Admin |

---

## Detailed Payloads

### 1. `POST /api/v1/recruitment/decisions` (Submit Decision)
**Request Body**:
```json
{
  "applicationId": 200,
  "decision": "APPROVED",
  "decisionType": "HIRE",
  "recommendation": "Extend offer for Staff level",
  "rationale": "Exceeded all technical and behavioral expectations.",
  "recommendedSalary": 210000.00,
  "recommendedCurrency": "USD",
  "recommendedTitle": "Lead Software Engineer",
  "requiresApproval": true,
  "approverId": 3
}
```

### 2. `POST /api/v1/recruitment/decisions/{id}/approve`
**Request Body**:
```json
{
  "approved": true,
  "approvalNotes": "Signed off by Compensation Committee"
}
```

### 3. `POST /api/v1/recruitment/decisions/{id}/return`
**Request Body**:
```json
{
  "reason": "Please obtain feedback from the lead architect first."
}
```

### 4. `POST /api/v1/recruitment/decisions/{id}/supersede`
**Request Body**:
```json
{
  "applicationId": 200,
  "decision": "APPROVED",
  "decisionType": "HIRE",
  "rationale": "Updated compensation and added signing bonus.",
  "recommendedSalary": 225000.00,
  "recommendedCurrency": "USD",
  "recommendedTitle": "Staff Software Engineer",
  "requiresApproval": true,
  "approverId": 3
}
```

