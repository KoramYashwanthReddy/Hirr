# HirrApp Module 08 — Contract Testing & Acceptance Plan

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-contract-testing-and-acceptance-plan.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Quality Assurance & Contract Testing Philosophy

In an enterprise recruitment platform, API breaking changes or contract drift can immediately derail hiring workflows, corrupt offer compensation calculations, or leak sensitive candidate PII.

HirrApp implements a **Three-Tier Contract Verification Architecture**:
1. **Tier 1 — Static Linting & Schema Verification:** Automated OpenAPI 3.1 schema generation and Spectral linting on every commit.
2. **Tier 2 — Consumer-Driven Contract (CDC) Testing:** Pact / Spring Cloud Contract suites running in CI to guarantee that producer updates never violate frontend or downstream service expectations.
3. **Tier 3 — MockMvc Integration & Concurrency Test Suites:** Comprehensive controller-level test suites validating status codes, optimistic locking, error envelopes, and IDOR boundary enforcement.

---

## 2. Consumer-Driven Contract (CDC) Specification

Contracts are defined from the perspective of the consumers (Frontend Web Client and downstream Microservices) and verified against the backend provider:

```
[Frontend / Consumer Test] ---> [Generates Pact Contract JSON]
                                          |
                                          v
                                [Pact Broker / Artifact Repo]
                                          |
                                          v
[Backend Provider Build] <--- [Verifies Provider against Pact Contract]
```

### 2.1 Sample Pact Contract: Application Stage Move (`recruiter-frontend -> application-service`)
```json
{
  "consumer": { "name": "hirrapp-recruiter-frontend" },
  "provider": { "name": "hirrapp-recruitment-backend" },
  "interactions": [
    {
      "description": "A request to move an application to a new stage",
      "providerState": "Application 1042 exists in SCREENING status at version 3",
      "request": {
        "method": "POST",
        "path": "/api/v1/applications/pipeline/move",
        "headers": {
          "Content-Type": "application/json",
          "Authorization": "Bearer regex:.*"
        },
        "body": {
          "applicationId": 1042,
          "toStage": "INTERVIEWING",
          "expectedVersion": 3,
          "reason": "Passed screening assessment"
        }
      },
      "response": {
        "status": 200,
        "headers": { "Content-Type": "application/json" },
        "body": {
          "success": true,
          "message": "Stage updated successfully.",
          "data": {
            "id": 1042,
            "status": "INTERVIEWING",
            "version": 4
          }
        }
      }
    }
  ]
}
```

---

## 3. MockMvc Controller Test Harness Specifications

Downstream implementation modules (Module 09 onwards) must provide automated MockMvc test suites covering positive, negative, and edge-case execution paths for every endpoint:

### 3.1 Test Category 1: Positive Contract & Schema Conformity
- **Test Objective:** Verify that valid requests produce exact HTTP status codes, correct envelopes, and strict camelCase serialization.
- **Sample Test Case:** `JobApplicationControllerTest.testSubmitApplication_Success()`
  - Send valid `JobApplicationSubmitRequest` with `Idempotency-Key`.
  - Assert HTTP status `201 Created`.
  - Assert `$.success == true`.
  - Assert `$.data.id` is non-null.
  - Assert `$.data.version == 1`.
  - Assert `$.timestamp` conforms to ISO-8601 UTC regex (`^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$`).

### 3.2 Test Category 2: Bean Validation & RFC 7807 Error Handling
- **Test Objective:** Verify that missing or malformed inputs return structured problem details.
- **Sample Test Case:** `OfferControllerTest.testCreateOffer_NegativeSalary_ReturnsProblemDetails()`
  - Send `OfferCreateRequest` with `baseSalary: "-5000.00"`.
  - Assert HTTP status `400 Bad Request`.
  - Assert `Content-Type` is `application/problem+json`.
  - Assert `$.type` equals `"https://api.hyrrapp.com/errors/validation-error"`.
  - Assert `$.errorCode` equals `"REC_ERR_VALIDATION_FAILED"`.
  - Assert `$.invalidParams[0].field == "baseSalary"`.

### 3.3 Test Category 3: Optimistic Concurrency Conflict (HTTP 409)
- **Test Objective:** Verify that stale version numbers trigger conflict handling without modifying state or recording outbox events.
- **Sample Test Case:** `ApplicationPipelineControllerTest.testMoveStage_StaleVersion_Returns409Conflict()`
  - Set up application with database version `4`.
  - Submit `MoveStageRequest` with `expectedVersion: 3`.
  - Assert HTTP status `409 Conflict`.
  - Assert `$.errorCode == "REC_ERR_CONCURRENCY_CONFLICT"`.
  - Assert `$.conflictDetails.submittedVersion == 3`.
  - Assert `$.conflictDetails.currentVersion == 4`.
  - Verify zero rows inserted into `outbox_events`.

### 3.4 Test Category 4: Security, Tenant Boundary & Blind Review Masking
- **Test Objective:** Verify that unauthorized users and cross-tenant requests are firmly rejected.
- **Sample Test Cases:**
  1. `InterviewControllerSecurityTest.testCrossTenantAccess_Returns403Forbidden()`:
     - User authenticated as Recruiter of Company 99 requests interview for Company 12.
     - Assert HTTP status `403 Forbidden`.
     - Assert security log records tenant access denial.
  2. `InterviewerControllerSecurityTest.testBlindReview_MasksCandidateIdentity()`:
     - Assigned interviewer requests candidate profile before submitting scorecard.
     - Assert `$.data.candidateName` matches `"Candidate #1042"`.
     - Assert `$.data.email` is null or redacted.

---

## 4. CI/CD Contract Gate Architecture

To prevent breaking changes from reaching production:

```
[Git Push / PR]
       |
       v
[Step 1: OpenAPI Spec Generation (mvn compile)]
       |
       v
[Step 2: Spectral Linter (spectral lint openapi.yaml)]
       |  (Fails if endpoints lack descriptions, tags, or RFC 7807 responses)
       v
[Step 3: Pact / Spring Cloud Contract Provider Verification]
       |  (Fails if provider breaks existing consumer contracts)
       v
[Step 4: MockMvc Unit & Integration Test Suite (627+ Tests)]
       |
       v
[Step 5: PR Merge Permitted]
```

---

**Next Artifact:** `module-08-requirement-to-api-traceability-matrix.md`

