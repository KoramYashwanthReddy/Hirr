# Module 14 — Security, Authorization, and Concurrency Report

## 1. Executive Summary

Module 14 establishes an airtight security model and robust concurrency controls for the HirrApp recruitment lifecycle. Key security outcomes include strict multi-tenant boundary enforcement via company-level authorization, fine-grained role-based transition permissions, tamper-resistant candidate self-service boundaries, and optimistic concurrency control using JPA `@Version` and client-supplied `expectedVersion` values.

---

## 2. Multi-Tenant Isolation & Authorization Architecture

### 2.1 Role-Based Access Control (RBAC)

The `ApplicationLifecycleEngine` implements role checks across three distinct authorization planes:

| Role Category | Permitted Transitions | Guard Conditions |
| :--- | :--- | :--- |
| **Candidate** (`ROLE_CANDIDATE`, `ROLE_JOB_SEEKER`) | `ANY_ACTIVE -> WITHDRAWN` | Must be owner of application (`ja.getUser().getId() == principal.getId()`). Cannot advance or reject. |
| **Recruiter / Hiring Manager** (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`) | Pipeline progressions (`APPLIED` through `OFFER`), Rejections (`ANY_ACTIVE -> REJECTED`) | Must be member of the employer company owning `job.getCompany().getId()`. Cannot confirm `HIRED`. |
| **Company Admin / Owner / Platform Admin** (`ROLE_COMPANY_ADMIN`, `ROLE_EMPLOYER`, `ROLE_SUPER_ADMIN`) | All valid transitions including final hire (`OFFER -> HIRED`) and rescission (`OFFER -> REJECTED`) | Full tenant or platform administrative authority. |
| **Interviewer** (`ROLE_INTERVIEWER`) | None directly via Lifecycle Engine | Must record feedback via evaluation rubrics (Module 17/20); cannot mutate pipeline state directly. |

### 2.2 Tenant Verification via `ApplicationRecruiterAuthorization`

Tenant boundaries are strictly checked before any recruiter-initiated transition is evaluated:

```java
// Authorization Guard in Controller/Service
applicationRecruiterAuthorization.assertCanManageApplication(actorUser, jobApplication);
```

This ensures that recruiters belonging to Company A cannot view or alter the lifecycle state of applications submitted to jobs posted by Company B, returning HTTP 403 Forbidden.

---

## 3. Terminal State Immutability & Anti-Tampering

The lifecycle engine enforces strict terminal state permanence:
- **Terminal States**: `HIRED`, `REJECTED`, `WITHDRAWN`.
- **Allowed Transitions Out**: None (`Set.of()`).
- **Policy Enforcement**:
  - Reopening a terminal application in-place is completely prohibited.
  - Any transition attempt from a terminal state throws `InvalidApplicationStatusTransitionException` (HTTP 409 Conflict).
  - Candidates desiring to re-apply must submit an entirely new application subject to the REC-001 90-day cooldown policy enforced by Module 13.

---

## 4. Concurrency Control & Race Condition Mitigation

Recruitment platforms experience race conditions when multiple recruiters, hiring managers, or automated integrations simultaneously interact with the same applicant.

### 4.1 Dual-Layer Optimistic Concurrency Control

1. **Client-Level Version Verification**:
   - The frontend/client passes `expectedVersion` in `ApplicationStatusTransitionRequest`.
   - If `command.getExpectedVersion() != null && !Objects.equals(ja.getVersion(), command.getExpectedVersion())`, the engine immediately rejects the request with HTTP 409 Conflict (`CONCURRENT_MODIFICATION`) prior to executing heavy validation or outbox insertion.
2. **JPA Database-Level Locking**:
   - `JobApplication` is annotated with `@Version private Long version;`.
   - On commit, Hibernate verifies that `version` in the database matches the entity version loaded at transaction start. If mismatched due to an interleaved transaction, an `OptimisticLockException` is thrown and rolled back.

### 4.2 Idempotency Safeguards

If a client retries a network request where `currentStatus == targetStatus`:
- If an exact retry is detected without version conflict, the lifecycle engine safely short-circuits or rejects with a clean informational message, preventing duplicate entries in `application_status_history` and duplicate outbox events.

