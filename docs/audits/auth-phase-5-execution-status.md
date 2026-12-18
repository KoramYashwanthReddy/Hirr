# HirrApp Enterprise Auth Phase 5 — execution status

**Status: Partial source implementation; not runtime-ready.** Phase 5 adds core-owned TOTP authenticator enrollment/verification and recovery codes behind a default-off persistence gate. Existing email OTP remains the active compatibility challenge when TOTP is not configured. WebAuthn/passkeys, native identity-service ownership, and enterprise MFA policy enforcement are not implemented. Identity cutover remains disabled.

**Planning inputs:** [Phase 1 baseline](auth-phase-1-baseline.md), [Phase 2 canonical schema](auth-phase-2-canonical-schema.md), [Phase 3 execution status](auth-phase-3-execution-status.md), [Phase 4 execution status](auth-phase-4-execution-status.md).  
**Table target:** 22 logical Auth tables. Phase 5 adds only the two Phase 2-approved tables: `authenticators` and `auth_recovery_codes`.  
**Database boundary:** migration authored only; not applied. PostgreSQL/Flyway reconciliation, V1_52/V1_53 checks and Phase 4 verification remain unresolved. `hyrrapp.auth.authenticator-storage-enabled` defaults false. No identity cutover or runtime behavior switch was activated.

## Implemented source functionality

### Core modular monolith

- Added RFC 6238 SHA-1, six-digit, 30-second TOTP primitive with one-step clock tolerance, random 160-bit secrets, Base32 encoding and `otpauth://` provisioning URIs.
- Added a JDBC adapter for the canonical `authenticators` and `auth_recovery_codes` relations. Storage is gated off by default, so the endpoints return 503 until the schema and keys are explicitly configured. This avoids attempting to use unverified relations.
- TOTP enrollment requires current-password confirmation, creates a 10-minute pending encrypted secret, verifies the first code before activation, persists the last accepted time counter, and uses a conditional counter update under transaction/row lock to reject replay. Multiple active TOTP authenticators are supported. Secret encryption is AES-256-GCM with caller-supplied 32-byte Base64 key and key ID as AAD; plaintext secret bytes are cleared from local buffers after use. The secret/provisioning URI is returned once during setup. No QR image is generated server side.
- Added authenticator listing, authenticated revocation with current-password reauthentication, TOTP secret erasure on revocation, last-active strong-factor removal prevention, session revocation, credential-version increment and trusted-device revocation on factor changes.
- Added ten random 128-bit, single-display recovery codes per set. Only HMAC-SHA-256 digests are persisted, using a separate configured 32-byte key. Rotation revokes the prior unused set atomically; consumption is a conditional `UPDATE` with row lock/`SKIP LOCKED`, so concurrent reuse can succeed at most once. Recovery-code management requires current-password reauthentication and MFA already enabled.
- Added a recovery-code login exchange. It validates the existing short-lived MFA challenge and account/credential state, consumes one code, audits use, revokes the pending challenge, and issues the normal access/refresh session response. Recovery does not create a trusted-device grant.
- Login challenge selection prefers TOTP when an active TOTP authenticator exists; otherwise existing email OTP remains available. Email OTP is explicitly identified as `EMAIL_OTP`, not phishing-resistant MFA. Existing enrollment email verification remains unchanged. Email cannot disable active TOTP; disabling that factor requires a current authenticator code, then revokes factors/sessions and advances credential version.
- Added blanket rate-limit classification for all POST/DELETE `/api/auth/2fa/**` requests in the core rate-limiting filter.

### Gateway and frontend

- The existing gateway `/api/auth/**` route covers the new APIs. Phase 3 keeps auth cutover default-off, so the core remains the active owner/writer. No new gateway route or identity traffic flag was enabled.
- React challenge flow now distinguishes TOTP from email OTP and supports single-use recovery-code exchange. Added React authenticator-management API and user-facing controls in the system-admin profile security tab for TOTP enrollment and recovery-code generation; sensitive values are shown only in the active view.
- Legacy settings API and UI now support TOTP enrollment, code confirmation, factor listing/removal, and recovery-code generation. User-provided strings are inserted as text nodes, not HTML. The setup secret is displayed once and the frontend explains email OTP is a separate recovery option.

### Migration

Added `src/main/resources/db/migration/V1_65__authenticators_and_recovery_codes.sql`, defining only the two approved tables with user FKs, unique credential references, WebAuthn credential uniqueness, factor/material and state checks, nonnegative counters, useful lookup indexes and single-use recovery state. It deliberately fails if either relation already exists rather than masking an unverified conflicting relation with `IF NOT EXISTS`. This DDL is a proposal until live schema reconciliation passes.

## Not implemented / known functional gaps

- **WebAuthn/FIDO2/passkeys and hardware keys:** no ceremony options, challenge binding, attestation/assertion validation, RP/origin enforcement, credential signature verification or counter handling are implemented. Migration fields are only prepared for Phase 2's approved unified authenticator relation. We did not substitute custom crypto or label stored public keys as passkey support.
- **Identity microservice:** it still issues/accepts email OTP only. It has no native TOTP/recovery persistence or endpoint parity. Existing default-off authoritative-writer and gateway cutover gates remain intact; a core compatibility route is not evidence of identity ownership. Native identity MFA is blocked on Phase 1–3 reconciliation and later cutover authorization.
- **React settings:** authenticator management was added to the system-admin profile surface; a general end-user React security-settings surface was not found/extended. Legacy settings is the end-user management path currently modified.
- **Enterprise MFA enforcement:** role/tenant policy fields elsewhere in IAM are not wired to a challenge policy here. No configurable requirement for phishing-resistant MFA, step-up for sensitive actions, or per-company grace/enforcement policy was added.
- **Recovery:** recovery-code login is implemented, but lost-factor account recovery review/workflow, identity proofing, cooling-off, notification and lockout policies are not. No security notification delivery path was added; existing audit logging is reused.
- **Trusted devices/adaptive challenges:** current trusted-device behavior remains the existing bounded policy; no change to its 30-day policy and no risk signals/adaptive step-up policy were implemented. Recovery-code login deliberately does not trust the device.
- WebAuthn library choice/dependency and Spring Security integration were not added. Spring Security's supported WebAuthn integration requires ceremony endpoints, CSRF-bound challenge state, persistence contracts and origin/RP configuration; implementing only browser APIs without verifier support would be unsafe. See [Spring Security Passkeys reference](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passkeys.html).
- Key provisioning/rotation/backup/recovery is an operations prerequisite. No KMS integration exists in this Phase 5 code; configured raw AES/HMAC keys must be managed out of band, and production enablement without key lifecycle integration is not approved.

## Verification evidence

| Check | Result | Evidence and limit |
|---|---|---|
| React auth regression suite | **Passed:** 8 tests, 0 failures. | `node --test frontend/tests/auth-react-experience.test.mjs`; local source tests. |
| Legacy JavaScript syntax checks | **Passed.** | `node --check frontend/app/user/settings/forms/two-factor/two-factor.js`, settings API, and auth adapter. |
| Frontend TypeScript check | **Passed:** `tsc --noEmit` exit 0 after fixing header typing and import path. | `frontend/node_modules/.bin/tsc.cmd --noEmit --pretty false -p frontend/tsconfig.json`; type-level only. |
| `git diff --check` | **Passed**, exit 0. | Git printed existing line-ending normalization warnings. |
| TOTP RFC vector probe | **Passed:** RFC 6238 SHA-1 vector returned `287082` at counter 1 and matched counter 1 at 59 seconds. | Compiled only `TotpSupport.java` with JDK 21 and ran a small local probe; not an application integration test. |
| Authenticator JUnit class | **Authored, not executed.** | `TotpSupportTest` covers the RFC vector/window and secret/provisioning URI. Maven test process stalled during compilation. |
| Root Maven focused test/compile | **Unverified; interrupted (exit 1).** | `.\mvnw.cmd -Dtest=TotpSupportTest,TwoFactorSettingsReauthenticationTest -Dsurefire.failIfNoSpecifiedTests=false test` reached javac over ~10,763 source files but produced no compiler diagnostics or completion before interruption. The exit 1 reflects interruption; no compile or test pass claim. |
| PostgreSQL/Flyway/backfill | **Blocked/unverified.** | No live catalog, migration checksum/history, V1_52/V1_53 reconciliation or V1_65 execution. No schema changes were applied. |
| Redis / replay concurrency / transactional integration | **Unverified.** | No live Redis or PostgreSQL concurrency tests. The service uses transactional SQL and guarded updates in source; database behavior is not certified. |
| Identity, gateway deployed E2E, frontends on deployed services | **Unverified.** | No deployed environment; identity cutover stays off. |

## Logical table count and ownership

| Inventory | Count/status |
|---|---|
| Phase 2 canonical logical Auth inventory | **22 planned** |
| Relations added by Phase 5 migration | **2 planned:** `authenticators`, `auth_recovery_codes` |
| New Phase 5 tables beyond Phase 2 target | **0** |
| Live physical tables/columns | **Unknown**; PostgreSQL unreachable/unverified |
| Actual core/identity duplicate ownership reconciliation | **Incomplete**; the core remains active writer while identity cutover is gated off |

The Auth schema target remains 22 tables; physical table count cannot be claimed. Identity authority over the new relations is future ownership work and was not activated.

## Phase 6 readiness

**Not ready for runtime rollout or identity cutover.** The source design advances TOTP and recovery-code capability, but incomplete WebAuthn, service parity, enterprise policy, general user management UI, unavailable database/Redis integration tests and Phase 1–4 blockers prevent Phase 6 readiness claims.

Before progression, complete in order:

1. Re-establish read-only PostgreSQL access and reconcile catalog, Flyway versions/checksums, V1_52/V1_53, user FKs, outbox ownership, and actual `authenticators`/`auth_recovery_codes` presence/content. Reconcile identity duplicate schemas. Do not apply V1_65 before this gate passes.
2. Complete backend compile and focused TOTP/recovery tests to final exit status; add PostgreSQL Testcontainers enrollment, replay, code reuse/parallel consume, replacement, disablement and rollback tests.
3. Integrate a maintained WebAuthn verifier (for example Spring Security's supported passkeys integration), explicit RP ID/allowed origins, CSRF-bound one-use challenges, credential persistence in the canonical table, registration/assertion ceremony tests and browser support. Never trust client-provided authenticator results.
4. Add core, identity, gateway and React/legacy contract parity behind explicit safe ownership controls. Preserve identity cutover defaults and prohibit dual writers.
5. Implement phishing-resistant MFA policy by account/tenant/role, step-up integration, accessible user authenticator management for both frontend surfaces, safe replacement, lost-factor recovery and idempotent security notifications through existing audit/outbox/notification owners.
6. Provision/rotate encryption and HMAC keys through approved KMS/secret management; test key ID rotation, backup and recovery. Set storage feature gate only after migration reconciliation and key health checks.
7. Execute real PostgreSQL/Redis race/failure tests and deployed gateway-to-service E2E/ingress checks; carry forward all Phase 1–4 gates. Identity cutover remains off until all prerequisites pass.
