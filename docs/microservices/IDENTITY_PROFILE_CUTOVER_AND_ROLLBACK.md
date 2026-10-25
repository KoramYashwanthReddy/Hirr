# IDENTITY & PROFILE CUTOVER AND ROLLBACK RUNBOOK

**Document:** Production-Ready Cutover & Rollback Runbook
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Ready for Execution (Planning Only — No Production Cutover Performed)

---

## 1. Cutover Prerequisites

Before triggering production cutover:
- [x] Identity Service deployed and health status `UP` (`/actuator/health`).
- [x] Profile Service deployed and health status `UP` (`/actuator/health`).
- [x] Shared JWT secret configured identically across Gateway, Identity, and Profile.
- [x] Internal service keys (`hyrrapp.security.internal-service-key`) distributed to services.
- [x] Database schemas migrated and verified in target environments.
- [x] Data reconciliation query confirms zero orphan records.
- [x] All 7 Maven reactor modules compile and pass tests.

---

## 2. Phased Cutover Procedure

### Phase 1: Internal S2S Verification (Canary)
- Direct internal calls between services tested using internal health and ping endpoints.
- Gateway routing remains pointed to `core`.

### Phase 2: Profile Service Cutover
- Set Gateway property: `hyrrapp.gateway.cutover-profile: true`.
- Dynamic route override redirects `/api/profile/**` and `/api/v1/profile/**` to `profile`.
- Monitor error rates on `/api/profile/**` for 15 minutes.

### Phase 3: Identity Service Cutover
- Set Gateway property: `hyrrapp.gateway.cutover-identity: true`.
- Dynamic route override redirects `/api/auth/**` and `/api/v1/identity/**` to `identity`.
- Monitor registration and login error rates for 15 minutes.

---

## 3. Immediate Rollback Runbook

### Rollback Trigger Criteria:
1. HTTP 5xx error rate on `/api/auth/**` or `/api/profile/**` exceeds 1.0%.
2. Authentication latency p95 exceeds 500ms.
3. Downstream services report token validation signature failures.

### Rollback Execution:
Execute property override or environment variable change:
```yaml
hyrrapp:
  gateway:
    cutover-identity: false
    cutover-profile: false
```
Invoke `GatewayRouteRegistry.applyCutoverOverrides()` (or restart Gateway instance).
Traffic immediately reverts to monolith `core` endpoints within seconds.
