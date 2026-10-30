# HirrApp Module 09 — Security Verification & Acceptance Plan

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-security-verification-and-acceptance-plan.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Security QA Architect & Penetration Testing Specialist  

---

## 1. Quality Assurance & Security Verification Methodology

The HirrApp recruitment platform mandates automated, regression-proof security verification integrated into the CI/CD pipeline. 

Testing suites must validate that security controls are active, un-bypassable, and auditable across every layer of the architecture:

```
[ CI/CD Security Verification Pipeline ]
       |
       +---> [ Tier 1: Static Application Security Testing (SAST) & Checkmarx ]
       |
       +---> [ Tier 2: MockMvc Controller Security & Negative RBAC Suites ]
       |
       +---> [ Tier 3: Multi-Tenant Boundary & Anti-IDOR Penetration Suites ]
       |
       +---> [ Tier 4: Concurrency, Optimistic Locking & Race Condition Tests ]
       |
       +---> [ Tier 5: Privacy, Blind Review & Sensitive Field Masking Tests ]
```

---

## 2. Comprehensive Security Test Scenarios

### 2.1 Category 1: Authentication & Session Integrity
| Test ID | Test Scenario | Execution Action | Expected Result | Evidence to Capture | Downstream Owner |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **SEC-TC-01** | Missing Authentication | Invoke `GET /api/v1/applications/pipeline/board` with no `Authorization` header. | HTTP `401 Unauthorized`; standard error envelope; zero data returned. | Response body and status code. | Module 10 |
| **SEC-TC-02** | Expired JWT Token | Invoke `GET /api/v1/applications/me` with a JWT whose expiration timestamp is in the past. | HTTP `401 Unauthorized`; `errorCode: "AUTH_ERR_EXPIRED"`. | Response body and token expiration claim. | Module 10 |
| **SEC-TC-03** | Tampered JWT Signature | Modify payload claim `role` from `USER` to `ADMIN` without re-signing with secret. | HTTP `401 Unauthorized`; signature validation failure logged. | Security audit log entry. | Module 10 |
| **SEC-TC-04** | Blacklisted Token Post-Logout | User logs out; immediately submits next request with same token before expiration. | HTTP `401 Unauthorized`; `errorCode: "AUTH_ERR_SESSION_REVOKED"`. | Redis blacklist key hit metric. | Module 10 |
| **SEC-TC-05** | Suspended Account Access | Set `user.enabled = false` in DB; submit request with previously valid token. | HTTP `401 Unauthorized` / `403 Forbidden`; `"Account suspended"`. | DB user state and error response. | Module 10 |

---

### 2.2 Category 2: Multi-Tenant Isolation & Anti-IDOR
| Test ID | Test Scenario | Execution Action | Expected Result | Evidence to Capture | Downstream Owner |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **SEC-TC-06** | Cross-Tenant Application Access | Recruiter of Company 10 requests `GET /api/v1/applications/2042` (belongs to Company 20). | HTTP `404 Not Found` (Anti-enumeration policy); access denied audit event recorded. | Server response and `audit_events` row. | Module 10, 11 |
| **SEC-TC-07** | Forged `X-Company-ID` Header | Recruiter of Company 10 sends `X-Company-ID: 20` on pipeline move API. | HTTP `403 Forbidden`; `"No active membership in company ID 20"`. | `TENANT_ACCESS_DENIED` in audit log. | Module 10, 11 |
| **SEC-TC-08** | Candidate IDOR Probe | Candidate 101 requests `GET /api/v1/candidate/applications/505` (owned by Candidate 102). | HTTP `404 Not Found`; zero candidate private data disclosed. | Response body and candidate ID check assertion. | Module 10, 23 |
| **SEC-TC-09** | Cross-Tenant Interview Creation | Recruiter of Company 10 attempts to schedule an interview for an application in Company 20. | HTTP `404 Not Found` or `400 Bad Request`; transaction aborted. | Rollback assertion; zero rows in `interviews`. | Module 13 |
| **SEC-TC-10** | Cross-Tenant Cache Isolation | Company 10 reads application 1042; Company 20 reads application 1042 with identical numeric ID. | Each tenant receives strictly their own company's cached record via `hirr:company:{cid}:...`. | Redis keys inspected; zero data overlap. | Module 10 |

---

### 2.3 Category 3: Role-Based & Resource-Level Authorization (ReBAC)
| Test ID | Test Scenario | Execution Action | Expected Result | Evidence to Capture | Downstream Owner |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **SEC-TC-11** | Unassigned Interviewer Evaluation | Interviewer A attempts `POST /api/v1/interviews/99/evaluations` where Interviewer B is assigned. | HTTP `403 Forbidden`; `"You are not an assigned interviewer for this round"`. | Security exception log. | Module 16 |
| **SEC-TC-12** | Recruiter Salary Snooping | Recruiter attempts `GET /api/v1/offers/77` for an executive role without compensation privilege. | HTTP `403 Forbidden`; salary fields redacted. | Response body assertion. | Module 18 |
| **SEC-TC-13** | Self-Approval of Hiring Decision | Hiring Manager who recorded decision attempts `POST /api/v1/recruitment/decisions/{id}/approve`. | HTTP `403 Forbidden`; **Two-Person Rule (REC-003)** blocks self-approval. | Service assertion error. | Module 17 |
| **SEC-TC-14** | Company Admin Global Escalation | Company Admin attempts `POST /api/v1/admin/platform/maintenance`. | HTTP `403 Forbidden`; platform-level administrative boundary enforced. | Spring Security authorization log. | Module 10 |

---

### 2.4 Category 4: Concurrency, Optimistic Locking & Race Conditions
| Test ID | Test Scenario | Execution Action | Expected Result | Evidence to Capture | Downstream Owner |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **SEC-TC-15** | Lost Update Race Condition | Two recruiters simultaneously submit stage move for Application 1042 with `expectedVersion: 3`. | Exactly one request succeeds (HTTP 200, version becomes 4); the other fails with HTTP `409 Conflict`. | Concurrency thread traces and DB version assertion. | Module 10, 11 |
| **SEC-TC-16** | Reapplication Cooldown Bypass | Candidate submits 2 rapid simultaneous applications for same job within 10 milliseconds. | Distributed Redis lock serializes requests; first succeeds (HTTP 201), second rejected (HTTP 429 / 400). | Redlock acquisition log; exactly one row created in `job_applications`. | Module 09, 10 |
| **SEC-TC-17** | Duplicate Domain Event Delivery | Event consumer receives `recruitment.offer.accepted.v1` twice. | Second execution hits unique constraint on `event_consumption_ledger`; skipped cleanly. | Deduplication ledger query; single side effect executed. | Module 10 |

---

### 2.5 Category 5: Privacy, Blind Review & Field Masking
| Test ID | Test Scenario | Execution Action | Expected Result | Evidence to Capture | Downstream Owner |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **SEC-TC-18** | Blind Review PII Masking | Assigned interviewer fetches candidate details before submitting scorecard. | Candidate full name is `"Candidate #1042"`; email and phone are null/redacted. | JSON response payload assertion. | Module 15, 16 |
| **SEC-TC-19** | Scorecard Peer Blindness | Interviewer A fetches interview evaluations before submitting their own scorecard. | Evaluator B's scores and notes are completely omitted from response. | Evaluator response list empty or filtered. | Module 16 |
| **SEC-TC-20** | Candidate Transparency Boundary | Candidate requests `GET /api/v1/candidate/applications/{id}`. | Sees user-facing milestone; internal recruiter notes and scorecard ratings strictly redacted. | Response body diff against internal admin DTO. | Module 23 |

---

### 2.6 Category 6: Subscription & Entitlement Security
| Test ID | Test Scenario | Execution Action | Expected Result | Evidence to Capture | Downstream Owner |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **SEC-TC-21** | Free Tier AI Sourcing Bypass | Free tier company attempts `POST /api/v1/recruitment/ai-screening/auto-rank`. | HTTP `403 Forbidden` / `402 Payment Required`; `errorCode: "ENTITLEMENT_REQUIRED"`. | `EntitlementEvaluationService` audit log. | Module 22 |
| **SEC-TC-22** | Expired Subscription Enforcement | Company subscription expires; recruiter attempts bulk candidate export. | Export blocked; HTTP `403 Forbidden`; prompt to renew subscription rendered. | Subscription evaluation decision object. | Module 22 |

---

**Next Artifact:** `module-09-recruitment-entitlement-security-boundaries.md`

