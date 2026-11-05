# Module 28 — Entitlement Enforcement Architecture

## 1. Executive Summary

Module 28 establishes the runtime entitlement enforcement, usage quota accounting, concurrency-safe reservations, and cross-service authorization framework for HirrApp's recruitment platform. Building directly upon the feature catalog, dynamic plan builder, and contract evaluation model delivered in Module 27, Module 28 transforms static catalog definitions and active subscription states into high-throughput, low-latency, and strictly fail-closed security enforcement guards.

The platform enforces entitlements exclusively across **8 canonical recruitment capabilities**:
1. `APPLICATION_PIPELINE`: Candidate pipeline stage definitions, custom movement rules, and status transitions.
2. `ADVANCED_SCREENING`: Multi-parameter candidate screening filters, knock-out criteria, and automated taggers.
3. `INTERVIEW_SCHEDULING` (Metered Quota): Multi-round interviewer slot scheduling, calendar synchronization, and automated participant invites.
4. `INTERVIEW_EVALUATION_SCORECARDS`: Structured scoring criteria, rubric-based feedback submission, and recommendation collection.
5. `HIRING_DECISION_WORKFLOW`: Collaborative offer approval sequences, rejection sign-offs, and compliance gatekeeping.
6. `OFFER_MANAGEMENT`: Compensation package formulation, formal offer letter drafting, and delivery tracking.
7. `CANDIDATE_RECRUITER_MESSAGING` (Metered Quota): Direct candidate InMail communications, candidate engagement sequences, and response tracking.
8. `RECRUITMENT_ANALYTICS`: Time-to-hire metrics, candidate pipeline velocity, source attribution, and recruiter productivity dashboards.

In accordance with platform governance, Module 28 contains **zero job-posting quotas, zero advertising promotion features, and zero artificial intelligence (AI) mechanisms**.

---

## 2. Architectural Topology & 4-Tier Security Pipeline

Every recruitment capability request traversing the gateway, API controllers, or internal service interfaces must pass through a mandatory, sequential 4-tier security evaluation:

```mermaid
flowchart TD
    Req[Incoming Recruitment Request] --> T1[Tier 1: Identity Authentication]
    T1 -->|Unauthenticated| E401[401 Unauthorized]
    T1 -->|Authenticated UserPrincipal| T2[Tier 2: Role Permissions RBAC]
    
    T2 -->|Insufficient Role| E403R[403 Forbidden: INSUFFICIENT_ROLE]
    T2 -->|RECRUITER / COMPANY_ADMIN / ADMIN| T3[Tier 3: Tenant Isolation & Membership]
    
    T3 -->|Not Active Company Member| E403T[403 Forbidden: UNAUTHORIZED_TENANT]
    T3 -->|Verified Active Member| T4[Tier 4: Subscription Entitlement Check]
    
    T4 -->|Subscription Inactive / Expired| E403S[403 Forbidden: SUBSCRIPTION_INACTIVE]
    T4 -->|Feature Not In Plan| E403F[403 Forbidden: FEATURE_NOT_ENTITLED]
    T4 -->|Boolean Feature Permitted| EXEC[Execute Business Operation]
    T4 -->|Metered Feature| QC[Concurrency-Safe Quota Reservation]
    
    QC -->|Quota Exceeded| E429[429 Too Many Requests: QUOTA_EXCEEDED]
    QC -->|Capacity Reserved| EXEC
```

### Tier 1: Identity Authentication
Extracts the caller identity from the `SecurityContext` (`UserPrincipal` or JWT bearer token). Anonymous callers are rejected immediately with HTTP 401 Unauthorized.

### Tier 2: Role Permissions (RBAC)
Validates that the caller holds an authorized organizational role (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_ADMIN`, or `ROLE_SUPER_ADMIN`). Generic candidates or unauthorized platform users are blocked from executing recruiter actions.

### Tier 3: Tenant Isolation & Resource Ownership
Enforces multi-tenant boundaries by cross-referencing caller identity against `CompanyMemberRepository`. Non-platform admins must be active members (`CompanyMemberStatus.ACTIVE`) in the specific target `companyId`. Header spoofing (e.g., passing foreign `X-Company-Id`) is neutralized because the authenticated principal's company membership is authoritative.

### Tier 4: Subscription Entitlement Evaluation
Consumes Module 27's `RecruitmentEntitlementEvaluationService` to resolve the company's active subscription and plan entitlement matrix. Checks:
- `isEntitled == true`
- Subscription status `ACTIVE` or `CANCEL_SCHEDULED`
- Current period end is in the future
- The specific feature key is present and `enabled == true`.

---

## 3. Quota Accounting & Two-Phase Reservation Model

Metered features (`INTERVIEW_SCHEDULING` and `CANDIDATE_RECRUITER_MESSAGING`) execute a two-phase reservation protocol:
1. **Pre-flight Phase (Reserve):**
   - Acquires a database row lock (`PESSIMISTIC_WRITE`) on `recruitment_usage_periods`.
   - Evaluates the core invariant:
     $$\text{Effective Usage} = \text{Committed Usage} + \text{Active Reserved Usage} + \text{Requested Units} \le \text{Quota Limit}$$
   - Increments `active_reserved_usage` and inserts a `recruitment_quota_reservations` entity in `RESERVED` state with a 15-minute expiration time-to-live (`expires_at = now + 900s`).
2. **Post-flight Phase (Commit or Release):**
   - **Commit:** If the business operation succeeds, commits the reservation: decrements `active_reserved_usage`, increments `committed_usage`, transitions reservation to `COMMITTED`, and appends an immutable entry to `recruitment_usage_ledgers`.
   - **Release:** If the operation fails or is aborted, transitions reservation to `RELEASED` and decrements `active_reserved_usage`, restoring capacity.
   - **Reconciliation:** A scheduled job periodically sweeps reservations with `status = 'RESERVED'` and `expires_at < now`, marking them `EXPIRED` and releasing their held capacity.

---

## 4. Cross-Service Fail-Closed Security

For microservice-to-microservice calls (e.g. Gateway to Billing, Recruitment Service to Billing):
- Internal endpoints under `/internal/v1/entitlements/**` are protected by `RecruitmentCrossServiceSecurityFilter`.
- Rejects requests lacking a valid `X-Internal-Service` and `X-Internal-Secret` matching the cluster secret key.
- Strips incoming internal headers from external requests to prevent client forgery.
- Sets authenticated `InternalServiceAuthenticationToken` and thread-local `InternalTenantContext`.

