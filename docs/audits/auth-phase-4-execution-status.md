# HirrApp Enterprise Auth Phase 4 — execution status

**Status:** Source-level hardening is implemented for password policy, breached-password screening, disposable-email screening, typed account lockout state, and identity login throttling. Runtime readiness is **not established**. Identity cutover remains disabled.

**Planning inputs:** [Phase 1 baseline](auth-phase-1-baseline.md), [Phase 2 canonical schema](auth-phase-2-canonical-schema.md), [Phase 3 execution status](auth-phase-3-execution-status.md).  
**Logical Auth target:** 22 tables, within the 21–23 requirement. This phase adds no table.  
**Migration status:** `V1_64__auth_account_abuse_state.sql` was authored but not applied. No database, data, runtime flag, or deployment was changed.

## Implemented

### Password handling

- Raised core and identity Argon2id parameters to 64 MiB memory, three iterations, parallelism one, 16-byte salt, and 32-byte output. Existing BCrypt matching and re-encoding paths remain in place for legacy hashes.
- Set the application password policy to 15–256 Unicode code points and DTO transport ceiling to 512 UTF-16 code units, including registration, password reset, company registration/owner, invitation acceptance, and user password change. React and legacy forms reflect the supported range and allow password-manager-friendly input. The React password meter no longer imposes character-class composition rules.
- Added Pwned Passwords range-protocol checks to core and identity registration, password reset, and password-change paths. The client sends only a five-character SHA-1 prefix, requests padding, has bounded connect/read timeouts, and does not log passwords. A check-service failure is treated as unavailable rather than silently accepted.
- Added a local common-password check and disposable-email-domain policy in the common code paths used by core and identity registration/OTP flows. Domain matching includes subdomains.

### Abuse controls and account state

- Added typed `failed_auth_count`, `locked_until`, and `last_authenticated_at` user fields in core and identity source mappings. Core and identity login update these fields atomically through repository update statements; failures are counted, the fifth failure establishes a 15-minute lock, and success/reset clears failure state. Locked login responses use the generic credential failure response.
- Added identity-side Redis account/network login throttling using HMAC-derived keys and one atomic Lua increment/expiry operation. Defaults are 10 account attempts and 60 network attempts per minute. It fails closed if Redis is unavailable. The client address uses the forwarded chain, so deployed trusted-proxy configuration remains a release requirement.
- Added `V1_64` to add typed state columns and a nonnegative counter constraint, with a guarded backfill from the Phase 1 `users.security_profile` JSONB values. The JSONB source is retained for repair. Future security-profile writes omit the migrated lock/count keys.
- Password reset and user password change clear account lockout state. Existing gateway and core rate-limiting controls remain in place.

## Files and change boundaries

Phase 4 source changes are in core/identity security configuration, common security helpers, auth services/controllers/repositories/DTOs, the additive migration and source schema snapshots, React auth forms/hooks/tests, and legacy password settings. The repository has extensive pre-existing Phase 1–3 and unrelated working-tree changes; this report does not attribute those changes to Phase 4.

The only new database objects proposed by this phase are three columns and a check constraint on the existing user relation; no table is introduced. Because no reachable PostgreSQL catalog or migration history was verified, neither the actual live column state nor the final physical/logical counts can be certified. The canonical planned count remains 22; physical counts remain unknown.

## Verification evidence

| Verification | Result | Scope/limit |
|---|---|---|
| Identity/common focused Maven tests | **Passed**, reactor success. Four common security tests, 13 identity extraction/lockout tests, and five native persistence tests reported passing. | Uses H2/MockMvc and test doubles; not PostgreSQL/Redis or deployed ingress. Includes invalid-login generic response and persisted lockout transition on H2. |
| React auth-focused Node tests | **Passed**, 8 tests, 0 failures. | Local frontend tests only. |
| Frontend API compatibility suite | Auth and API test cases printed as passing in the captured log, but the process was interrupted and returned exit 1; **not counted as a passing suite**. | Re-run to completion before release. |
| TypeScript check | **Passed**, `tsc --noEmit` returned exit 0 with no diagnostics. | Static type check only. |
| Core Maven compile | **Unverified**. Maven reached compilation of approximately 10,760 sources but produced no final compiler result before the command was interrupted. | No compile-pass claim. |
| PostgreSQL catalog/Flyway/backfill verification | **Blocked/unverified**. | No V1_64 execution, no V1_52/V1_53 reconciliation, and no live row-count/backfill check. |
| Redis distributed concurrency/failure behavior | **Unverified**. | No live Redis test was run. Lua behavior has not been validated against deployed Redis topology. |
| Gateway/service ingress, end-to-end registration/recovery/login and concurrency | **Unverified**. | No deployed service environment was available. Identity cutover remains off. |

The repository check `git diff --check` completed without whitespace errors; Git emitted line-ending normalization warnings for existing modified files.

## Standards fit and remaining gaps

This improves the baseline against NIST SP 800-63B-4's 15-character single-factor minimum and compromised-password screening, and against OWASP ASVS 5.0 authentication controls. The current design is not yet sufficient to claim an enterprise 9.5+/10 result:

- The local common-password corpus is not demonstrated to satisfy OWASP ASVS 5.0's recommended available set of at least 3,000 passwords matched to the policy. HIBP service availability, response parsing against live responses, and operational privacy review remain unverified.
- Disposable-email screening is a finite static list, not a maintained domain-intelligence feed. Add domain data lifecycle and false-positive review before treating it as comprehensive.
- No suspicious-login/new-device risk scoring or user security notification was added. Use the established notification/outbox path with delivery/replay guarantees in a later phase.
- Lockout atomicity has source/H2 coverage only. Validate failed-attempt races, success/failure ordering, reset races, and multi-instance behavior against PostgreSQL. Confirm lockout state fields coexist with the actual user schema and Phase 1 JSONB data.
- Calibrate Argon2 memory/iteration settings under production JVM concurrency and memory limits; 64 MiB per concurrent verification can raise resource exhaustion risk without admission controls.
- Account, network, and endpoint controls are not yet proven consistent across gateway, core, and identity. Validate trusted proxy handling and distributed limiter behavior before exposure.
- Registration/recovery enumeration, credential stuffing, automated abuse, notification delivery, and legacy frontend errors need deployed E2E/security review.

References: [NIST SP 800-63B-4](https://pages.nist.gov/800-63-4/sp800-63b.html), [OWASP ASVS 5.0 Authentication](https://github.com/OWASP/ASVS/blob/master/5.0/en/0x15-V6-Authentication.md).

## Table count and Phase 5 readiness

| Measure | Status |
|---|---|
| Canonical logical Auth tables | 22 planned; no Phase 4 table added |
| Source relation changes | Three typed columns plus a check constraint on existing users relation |
| Live physical table/column counts | Unknown; PostgreSQL unreachable/unverified |
| Migration/backfill | Authored only; not applied |
| Identity cutover | Disabled; Phase 3 gates remain authoritative |
| Phase 5 readiness | **Not ready for runtime progression.** Source work can be reviewed, but production rollout depends on Phase 1–3 reconciliation plus the Phase 4 gates below. |

## Required before Phase 5/runtime rollout

1. Re-establish approved read-only PostgreSQL access. Verify live catalogs, Flyway versions/checksums, V1_52 backfill, V1_53 retirements, V1_64 applicability, FKs, outbox ownership, and all data before any migration decision.
2. Re-run the root Maven compile and focused core tests to a final exit status; resolve any compilation failures.
3. Complete PostgreSQL concurrent lockout/reset tests and Redis multi-instance Lua/rate-limit tests, including outage, TTL expiry, and proxy spoofing cases.
4. Complete gateway-to-service and both frontend regression/E2E tests for registration, login, recovery, email verification, lockout, generic error behavior, and password-manager flows.
5. Establish and verify a policy-matched 3,000+ common-password corpus, HIBP availability/error policy, and maintained disposable-domain source.
6. Define risk-based login signals and security notifications through existing audit/outbox/notification infrastructure, with idempotency and delivery recovery.
7. Load-test Argon2 and rate controls under production-like concurrency and confirm no authentication-path bypass or direct service ingress.
8. Keep `hyrrapp.gateway.cutover-identity` and identity writer flags disabled until all Phase 1–4 gates pass.
