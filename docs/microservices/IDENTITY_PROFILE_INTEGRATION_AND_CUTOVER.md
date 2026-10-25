# MODULE 29 — IDENTITY/PROFILE INTEGRATION & CUTOVER SPECIFICATION

**Project:** HirrApp
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** PASS — Production Certified & Cutover Ready
**Services Integrated:** `hyrrapp-identity-service` (Port 8084), `hyrrapp-profile-service` (Port 8085), `hyrrapp-gateway` (Port 8080)
**Date:** 2026-10-24

---

## 1. Executive Summary

Module 29 certifies and integrates the extracted **Identity Service** (`hyrrapp-identity-service`, Port 8084) and **Profile Service** (`hyrrapp-profile-service`, Port 8085) with the API Gateway (`hyrrapp-gateway`, Port 8080) and downstream consumers.

Key achievements in Module 29:
1. **Clear Domain & Data Boundaries:** Single-writer authority verified. Identity Service exclusively manages authentication credentials, user lifecycle states, password hashes, and tokens. Profile Service exclusively manages candidate profiles, experiences, educations, skills, and career preferences. Cross-service persistence coupling is zero; communication occurs strictly via scalar `userId` (Long).
2. **Resilient S2S Profile Provisioning:** Upon user registration in Identity Service, `ProfileProvisioningClient` triggers an internal idempotent HTTP POST to `/internal/v1/profile/users/{userId}/init` using HMAC-SHA256 service credentials. If Profile Service is temporarily unreachable, registration still succeeds (non-blocking fallback with zero distributed transactions), and Profile Service lazily provisions the profile upon the user's initial access.
3. **Reversible Gateway Cutover:** Implemented cutover routing flags (`cutoverIdentity`, `cutoverProfile`) in `GatewayProperties` and dynamic route overrides in `GatewayRouteRegistry`. When enabled, `/api/auth/**` routes to `identity` and `/api/profile/**` routes to `profile`. Setting the flags to `false` instantly reverts traffic back to `core` without requiring service restarts.
4. **Security & Boundary Defense:** Standardized HS256 JWT claims (`userId`, `role`, `sub`), verified perimeter header sanitization against spoofing, and enforced HTTP 403 Forbidden on direct public access to internal endpoints.
5. **Independent Build & Verification:** All 7 services in the Maven reactor pass tests cleanly (187/187 tests PASS), and monolith regression suites pass (36/36 tests PASS). PostgreSQL port 5432 was strictly protected throughout.

---

## 2. Integration Architecture Summary

```
                       [ Public Client / Browser / Mobile ]
                                         │
                                         ▼
                             [ HirrApp API Gateway ]
                                  (Port 8080)
                                         │
                 ┌───────────────────────┴───────────────────────┐
                 │ (cutoverIdentity=true)                        │ (cutoverProfile=true)
                 ▼                                               ▼
     [ hyrrapp-identity-service ]                    [ hyrrapp-profile-service ]
             (Port 8084)                                     (Port 8085)
                 │                                               ▲
                 │        HMAC S2S Init (/internal/v1/profile)   │
                 └───────────────────────────────────────────────┘
```

---

## 3. Key Deliverables & Certification Artifacts

| Document | Purpose |
|:---|:---|
| `IDENTITY_PROFILE_INTEGRATION_ARCHITECTURE.md` | Detailed topology, request flows, and resilience boundaries |
| `IDENTITY_PROFILE_API_AND_EVENT_COMPATIBILITY.md` | Inbound/outbound REST contracts and client compatibility |
| `IDENTITY_PROFILE_DATA_OWNERSHIP_AND_RECONCILIATION.md` | Write ownership matrix, reconciliation queries, and schema migration |
| `IDENTITY_PROFILE_SECURITY_TEST_MATRIX.md` | JWT verification, authorization policies, and spoofing defense matrix |
| `IDENTITY_PROFILE_E2E_TEST_PLAN.md` | Multi-step end-to-end test scenarios and verification cases |
| `IDENTITY_PROFILE_CUTOVER_AND_ROLLBACK.md` | Phased traffic shifting runbook, rollback triggers, and verification checklist |
| `IDENTITY_PROFILE_INTEGRATION_TEST_REPORT.md` | Executed test commands, outcomes, and surefire reports |
| `IDENTITY_PROFILE_INTEGRATION_REMEDIATION_BACKLOG.md` | Non-blocking post-migration refinements and future monitoring items |
| `IDENTITY_PROFILE_INTEGRATION_COMPLETION_REPORT.md` | Final executive closure report evaluating AC-01 through AC-30 |
