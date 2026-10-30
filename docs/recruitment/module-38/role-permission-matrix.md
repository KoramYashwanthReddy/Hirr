# Role-Permission Matrix & Access Control Specification

## 1. Executive Summary
This document establishes the definitive Role-Based Access Control (RBAC) and Attribute-Based Access Control (ABAC) matrix for the HirrApp recruitment platform. Access control enforces strict tenant isolation, least privilege, and role-appropriate boundaries across administrative, recruitment, evaluation, and candidate self-service operations.

---

## 2. Platform Roles & Definitions

| Role Identifier | Role Name | Primary Responsibility | Data Scope |
|---|---|---|---|
| `ROLE_SUPER_ADMIN` | Platform Super Administrator | Global platform administration, system telemetry, cross-tenant compliance oversight. | Cross-tenant / Global |
| `ROLE_COMPANY_ADMIN` | Tenant / Company Administrator | Tenant onboarding, subscription tier management, company-wide user management, recruitment governance. | Single Tenant (Own Company) |
| `ROLE_RECRUITER` | Recruiter | End-to-end recruitment lifecycle operations: job postings, candidate sourcing, application pipeline, offer drafting. | Single Tenant (Own Company) |
| `ROLE_HIRING_MANAGER` | Hiring Manager | Job requisition ownership, candidate review, final hiring decisions, interview scorecard review. | Single Tenant (Own Company & Assigned Requisitions) |
| `ROLE_INTERVIEWER` | Technical / Cultural Interviewer | Conducting candidate interviews, submitting scorecards and evaluations. Blind review constraints apply. | Assigned Interviews Only |
| `ROLE_CANDIDATE` | Job Applicant / Candidate | Submitting applications, viewing self status, uploading pre-hire docs, signing offers. | Self (Own Applications / Offers Only) |

---

## 3. Comprehensive Endpoint Access & Permission Matrix

| Endpoint Route | HTTP Method | Permitted Roles | Additional Conditions / Restrictions |
|---|---|---|---|
| `/api/recruitment/jobs/**` | GET | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `SUPER_ADMIN` | Filtered strictly by caller's `companyId`. Public job board uses unauthenticated `/api/public/jobs/**`. |
| `/api/recruitment/jobs` | POST | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` | Requisition created within caller's company. |
| `/api/recruitment/jobs/{jobId}` | PUT/PATCH | `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN` | Must belong to caller's company. |
| `/api/recruitment/applications/**` | GET | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Scoped to caller's company. Candidates use `/api/candidate/applications/**`. |
| `/api/recruitment/applications/{appId}/transition` | POST | `RECRUITER`, `COMPANY_ADMIN` | Pipeline status transition governed by state machine. |
| `/api/recruitment/applications/{appId}/decision` | POST | `HIRING_MANAGER`, `COMPANY_ADMIN`, `SUPER_ADMIN` | Recruiters cannot make final hire/reject decision. |
| `/api/recruitment/applications/{appId}/decision/override` | POST | `COMPANY_ADMIN`, `SUPER_ADMIN` | Executive override. Requires explicit business justification. Recruiter/Hiring Manager blocked. |
| `/api/recruitment/interviews/schedule` | POST | `RECRUITER`, `COMPANY_ADMIN` | Interviewers cannot schedule interviews directly. |
| `/api/recruitment/interviews/{id}/evaluations` | POST | `INTERVIEWER`, `RECRUITER`, `COMPANY_ADMIN` | Interviewer can only submit for their assigned session. |
| `/api/recruitment/interviews/{id}/evaluations` | GET | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | **Blind Review Invariant:** Interviewer cannot view until own evaluation is submitted. |
| `/api/recruitment/offers` | POST | `RECRUITER`, `COMPANY_ADMIN` | Draft offer creation within company salary bands. |
| `/api/recruitment/offers/{id}/approve` | POST | `COMPANY_ADMIN`, `SUPER_ADMIN` | Executive approval required before release to candidate. |
| `/api/recruitment/offers/{id}/extend` | POST | `RECRUITER`, `COMPANY_ADMIN` | Release offer to candidate post-approval. |
| `/api/candidate/offers/{id}` | GET | `CANDIDATE` | Object-level authorization: Candidate must own the offer. |
| `/api/candidate/offers/{id}/accept` | POST | `CANDIDATE` | Candidate must own the offer; offer must be in `EXTENDED` status. |
| `/api/recruitment/documents/**` | GET | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Scoped to tenant. Candidate can access own via candidate endpoints. |
| `/api/candidate/pre-hire/**` | GET/POST | `CANDIDATE` | Candidate pre-hire onboarding documentation self-service. |

---

## 4. Separation of Duties (SoD) & Governance Rules

1. **Executive Decision Override**:
   - Recruiters and Interviewers are strictly prohibited from approving hiring decisions or executing decision overrides.
   - Overrides require `ROLE_COMPANY_ADMIN` or `ROLE_SUPER_ADMIN` and mandatory `@NotBlank overrideReason`.

2. **Offer Approval Hierarchy**:
   - Recruiters may draft offers (`DRAFT`), but cannot mark offers `APPROVED`.
   - Offers exceeding department budget or equity limits require formal executive approval (`ROLE_COMPANY_ADMIN`).

3. **Blind Evaluation Isolation**:
   - Interviewers are prevented from observing other interviewers' evaluations until their own scorecard is in `SUBMITTED` state, eliminating peer anchoring bias.

4. **Candidate Privilege Demarcation**:
   - Candidate accounts have zero access to administrative recruitment APIs (`/api/recruitment/**`).
   - Candidate endpoints (`/api/candidate/**`) verify user token ownership against `candidateId` and reject IDOR attempts.\n