# IDENTITY SERVICE MIGRATION & CUTOVER STRATEGY

**Project:** HirrApp
**Phase:** F — Identity & Profile Service Extraction
**Module:** 27 of 50

---

## 1. Staged Migration Plan

```
[Phase E: Security Baseline (Module 26)]
                   │
                   ▼
[Stage A: Compatibility & Verification (Module 27)]  <── CURRENT STAGE (PASS)
  - Extract hyrrapp-identity-service Maven microservice
  - Independent build & H2 test validation verified
  - S2S internal contracts & token format verified
  - Gateway routes registered for /api/v1/identity/** & /internal/v1/identity/**
  - Monolith auth routes remain unchanged to prevent regressions
                   │
                   ▼
[Stage B: Profile Extraction & Shadow Validation (Module 28)]
  - Extract hyrrapp-profile-service
  - Link Profile to Identity via scalar userId
                   │
                   ▼
[Stage C: Controlled Cutover & Traffic Migration (Module 29)]
  - Switch Gateway /api/auth/** routing to hyrrapp-identity-service
  - Enable database synchronization checkpoints
                   │
                   ▼
[Stage D: Post-Cutover Decommissioning & Monolith Cleanup (Module 30)]
  - Remove monolithic auth controllers & repositories
```

---

## 2. Cutover Preconditions Checklist

- [x] Independent Maven build boundary passes cleanly without monolith dependency.
- [x] Unit, security, and integration test suites pass with 100% success rate.
- [x] Zero cross-domain JPA entity coupling in `IdentityUser`.
- [x] Refresh token rotation and replay attack detection proven.
- [x] PostgreSQL port 5432 verified uncontacted.
- [ ] Database data migration executed against isolated staging environment (Deferred to Module 29).
- [ ] Production cutover authorized by engineering leadership.

---

## 3. Rollback Strategy

If anomalies occur during Stage C cutover:
1. **Gateway Reversion:** Revert gateway route `"auth"` target back to `"core"` via runtime configuration (`properties.routes.auth.target=core`).
2. **Token Compatibility:** Because token signing secrets and algorithms are identical, tokens issued by either service remain valid across the ecosystem.
3. **Data Reconciliation:** Run reconciliation script matching `auth_refresh_tokens` and password update timestamps.\n