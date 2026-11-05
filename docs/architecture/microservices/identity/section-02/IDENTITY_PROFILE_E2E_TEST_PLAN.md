# IDENTITY & PROFILE END-TO-END TEST PLAN

**Document:** End-to-End Integration & Cutover Test Plan
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Executed & Certified

---

## 1. Test Suite Architecture

The end-to-end testing verifies the integration lifecycle across Gateway, Identity Service, and Profile Service without accessing PostgreSQL port 5432:

```
[ Mock / In-Memory H2 Isolated DB ]
               ▲
               │
[ Unit & Integration Test Suites ]
  ├── Module27IdentityServiceExtractionTest (10 tests)
  ├── Module28ProfileServiceExtractionTest  (10 tests)
  └── Module29IdentityProfileIntegrationTest (11 tests)
```

---

## 2. Executed Test Journeys

### Journey 1: User Registration, S2S Provisioning & Authentication
1. Client submits registration to `/api/auth/register`.
2. Identity Service creates `IdentityUser` with hashed password.
3. Identity Service calls Profile Service `/internal/v1/profile/users/{userId}/init`.
4. Profile Service idempotently initializes `CandidateProfile`.
5. Client receives JWT and authenticates.
- **Verification:** Automated in `Module27IdentityServiceExtractionTest` and `Module29IdentityProfileIntegrationTest`.

### Journey 2: Gateway Cutover & Reversibility
1. Route registry starts in baseline state (`cutoverIdentity=false`, `cutoverProfile=false`).
2. `/api/auth/login` maps to `core`.
3. Cutover activated: `cutoverIdentity=true`, `cutoverProfile=true`.
4. `/api/auth/login` dynamically maps to `identity`; `/api/profile` maps to `profile`.
5. Rollback triggered: flags reset to `false`.
6. Routes dynamically restore `core` target with zero application restart.
- **Verification:** Automated in `Module29IdentityProfileIntegrationTest`.

### Journey 3: Perimeter Defense & Spoofing Prevention
1. External caller sends spoofed `X-Internal-Service-Key` on `/api/profile/me`.
2. Gateway sanitization filter intercepts and strips internal headers.
3. External caller attempts direct call to `/internal/v1/profile/users/1/init`.
4. Gateway rejects request with HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`.
- **Verification:** Automated in `Module29IdentityProfileIntegrationTest`.
