# HirrApp Auth Phase 1 — baseline, contracts and verification record

**Status:** Phase 1 source audit complete; live PostgreSQL verification blocked.  
**Scope:** Authentication, identity, federation, sessions, tenant provisioning and authentication-dependent membership/role context. Standalone IAM governance and business authorization are excluded.  
**Change boundary:** Documentation only. No runtime source, configuration, migration or database was changed. No cutover was initiated.

**Schema design constraint (user direction):** retain **21–23 logical Auth tables, targeting 22**, by reusing existing schemas and shared infrastructure. This is a logical ownership count, not a reason to force state into JSONB or Redis. Existing tables remain until data and caller compatibility are proven; the target count does not authorize dropping functionality.

## Executive decision

The repository has a modular Spring monolith that remains the default `/api/auth/**` owner, plus an identity service that duplicates much of that API. The gateway has an opt-in identity cutover (default `false`). The two owners have materially different feature and persistence coverage. The React and legacy browser clients still call the monolith-compatible `/api/auth/**` surface. Phase 2 must therefore start with contract/ownership reconciliation and a deployment-backed schema baseline; it must not enable cutover.

The repository source-defined inventory contains **24 core-schema auth/auth-adjacent tables** and **5 identity-service schema table definitions** (29 table definitions across two owners). The recommended design target is **22 logical Auth tables**: exclude the two connected-app integration tables from Auth ownership; consolidate the three duplicated identity-service definitions (`users`, `auth_refresh_tokens`, `external_identities`) onto their existing core logical tables; reconcile the two provider-configuration candidates into one canonical logical table; reuse the existing bounded Redis challenge facility and shared audit-chain infrastructure instead of retaining separate OTP/audit tables; and add one `authenticators` table for credential-level MFA lifecycle. This is a proposed domain boundary, not evidence duplicate physical tables have been consolidated. The 22 is not a verified deployed PostgreSQL count. A further **17 retired table names** are dropped by core migration V1_53; do not add them to the current inventory. PostgreSQL at `127.0.0.1:5432` and `:5433` was unreachable; Docker was unavailable and `psql` was absent. Consequently the deployed catalog, installed Flyway versions/checksums, and actual application of V1_52/V1_53 are unverified blockers.

## Evidence and limits

Evidence is repository source and migration DDL, not a running deployment. Primary sources inspected include `AGENTS.md`, the backend/UI/DB rule files, database README and migration governance, monolith auth/identity/company controllers and services, identity service schema/controller, gateway route registry/properties, React auth APIs/session, legacy auth manager/adapters, and migrations V1_52/V1_53. The checkout contained extensive pre-existing modifications/untracked files; they were not edited. Static routes and schemas describe the checked-out tree only. A frontend route is not proof that a server or gateway serves it. No tests, migrations, SQL or benchmarks were run.

**Standards used as targets, not certifications:** [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/), [NIST SP 800-63B-4](https://pages.nist.gov/800-63-4/sp800-63b.html), and [RFC 9700](https://www.rfc-editor.org/rfc/rfc9700.html). No ASVS assessment, NIST conformance determination, or OAuth security certification was performed. Phase 1 establishes evidence and controls needed for those assessments; it does not claim compliance.

## Pending Phase 1 database verification — attempted

| Check | Observed evidence | Result |
|---|---|---|
| Effective local project target | Resolved the checked-out `.env`/`src/main/resources/application.yaml` datasource defaults without emitting credentials: `localhost:5432/HyrrApp` | Target identified; this is local project config, not proof of production target |
| PostgreSQL reachability | TCP connection to configured `localhost:5432` timed out; prior bounded checks found `127.0.0.1:5432` and `:5433` unavailable. No listener appeared in the permitted local listener query. Docker engine was unavailable. `Get-Service` could not access Service Control Manager. | **Blocked. No PostgreSQL protocol session or SQL statement was executed.** |
| Client/tool availability | `psql`/`pg_dump` absent; Python PostgreSQL modules (`psycopg`, `psycopg2`, `pg8000`, `jaydebeapi`) absent. Cached PostgreSQL JDBC jars exist in Maven cache, but cannot overcome unreachable server. | No alternate connection path available |
| Live physical table/catalog inventory | No connection | **Not verified. No live table count.** |
| `flyway_schema_history` installed versions, success, installed checksum, execution time | No connection | **Not verified.** Local migration files are not evidence of applied history. |
| V1_52 / V1_53 applied state or deployed Flyway checksum match | No connection | **Not verified.** |
| Local source file fingerprints (SHA-256, not Flyway checksum) | V1_52 `6877C35762B6A1077AFDB20FEF2288545A26B0C32DC647D5EC00AE3317ECA9C6`; V1_53 `AF936DEE6C20C2B192F44EFD130FFA072DDCB09F2992335B149EA26F997875AB` | Reproducible fingerprints of the checked-out files only; cannot compare to deployed Flyway history |

### Static migration reconciliation (source only)

V1_52 visibly adds JSONB targets then copies profile and experience rows, aggregated career goals and job preferences, onboarding state, user/company registration drafts, latest role activation into pending memberships/activation data, and IAM security profiles into `users.security_profile`. It creates lower-email, membership activation and provider-subject indexes. This establishes intended DML and schema changes, not row preservation: there are no observed before/after row counts, hashes, null/duplicate/orphan checks, or deployed-schema results. The V1_52 script does not visibly backfill `company_registration_email_verifications` into a durable relation; classify those source rows as **unresolved disposition**, not confirmed loss or preservation.

V1_53 uses explicit `DROP TABLE IF EXISTS` for 17 named tables, orders preference children before the preference parent, and does not use `CASCADE`. Its comments state that V1_52 copied durable data. The source does not prove the script ran, that dependent readers/writers were stopped, or that unexpected dependencies and historical rows were reconciled in the target environment. Later migration files V1_55–V1_63 exist in the checkout; whether they are applied is unknown.

### Reconciled counts and interpretation

| Count category | Verified value | Meaning |
|---|---:|---|
| Core source inventory in this audit | 24 auth/auth-adjacent rows in the core table matrix | Repository design inventory; mixes identity with adjacent tenant, screening, audit and connected-app tables |
| Identity-service schema definitions | 5 | Clean-install compatibility schema definitions; 3 duplicate core logical capabilities plus OTP challenge and identity audit |
| Source-defined schema rows combined | 29 | Counts both physical definitions of the 3 duplicated capabilities; not a live count |
| V1_53 historical retirements | 17 names | Drop statements in source file, not evidence of current presence/absence |
| Live PostgreSQL physical tables / exact logical live Auth tables | **Unknown** | Database unreachable; cannot report an actual deployed count |
| Recommended logical Auth target | **22** | Design target, not observed database state; integration OAuth tables are outside Auth ownership; service duplicates consolidate logically; shared audit infrastructure is reused; one proposed `authenticators` table supports credential-level MFA lifecycle |

Identity-service `auth_audit_events` is a 5th schema definition, not a sixth duplicate core table. The core audit chain is shared infrastructure and the proposed target does not create another audit store. The 22 logical target includes auth-dependent tenant/membership and screening capabilities called out in the target inventory; connected-app integration tables remain owned and counted by their integration domain. The 22 target must be reconciled against the eventual live catalog before any removal or cutover plan is approved.

## Technology and architecture

- **Monolith:** Java/Spring Boot modular application, Spring Security, Spring Data JPA/Hibernate, PostgreSQL/Flyway, Redis, JWT (JJWT per repository rules/configuration), SMTP-backed email and provider HTTP clients. Exact resolved versions must be taken from current Maven dependency trees and deployed build artifacts; this audit does not infer a dependency’s presence from the target rules alone.
- **Identity service:** separate Spring application with `IdentityAuthController`, internal identity lookup/token verification endpoints, PostgreSQL-compatible schema and Redis-backed token/session concerns. Its schema is a clean-install compatibility baseline; migration governance says shared core DDL remains under core Flyway and both applications retain writers. It is not yet a proven single-writer identity authority.
- **Gateway:** explicit route registry. `/api/auth/**` defaults to core; `cutoverIdentity=false`. `/api/v1/identity/**` routes to identity, and `/internal/v1/identity/**` is marked internal. No explicit `/api/v1/sso/**` or `/api/v1/scim/**` route was found in the registry; registered-route matching can reject absent routes. Direct service ingress/network policy was not verifiable from local source alone.
- **Frontends:** React/TypeScript auth feature and session helpers coexist with legacy vanilla browser code. Both call `/api/auth/**`; company-registration has a separate `/api/company/register/**` OTP flow. Browser clients keep access-token state in memory in the inspected React session code and use same-origin credentials for refresh; legacy code has a separate CSRF/refresh implementation. These are parallel client implementations, not a shared SDK contract.
- **Stores/providers:** PostgreSQL owns durable account, credential, refresh-token, provider-link and SSO state. Redis holds ephemeral OTP/recovery/OAuth state, JWT revocation and session revocation signals. Google/Microsoft social OAuth integrations, configured enterprise OIDC/SAML-style SSO, SCIM provisioning, and third-party integration OAuth are distinct flows and must not be conflated.

## Endpoint, route, caller and compatibility inventory

The method/path groups below are controller mappings in the checked-out source. Aliases share an implementation unless noted. `Core` means monolith controller; `ID` means identity service. Frontend callers named in each row were located in React (`frontend/src`) or legacy (`frontend/js` / `frontend/auth` / `frontend/app`). Company onboarding endpoints are included only where they create/select a principal or membership.

| Capability and endpoint group | Implementer / owner today | Caller / gateway compatibility |
|---|---|---|
| CSRF `GET /api/auth/csrf`; OTP `POST /api/auth/send-otp`, `/verify-otp`; account `POST /api/auth/register`, `/login`, `/refresh`, `/forgot-password`, `/reset-password`; principal `GET /api/auth/me`; sessions `GET/DELETE /api/auth/sessions[/{sessionId}]`; logout `POST /api/auth/logout` | Core `AuthController`; overlapping ID `IdentityAuthController` for all listed paths (ID aliases also expose register/login/refresh/recovery/me under `/api/v1/identity/...`) | React auth API, `core/auth/session.ts`, `core/auth/csrf.ts`, legacy `auth-manager.js`, legacy `auth.adapter.js`; `/api/auth/**` defaults gateway→Core. Parity is not established. |
| MFA `POST /api/auth/2fa/verify`, `/resend`, `/enable`, `/enable/verify`, `/disable`, `/disable/verify`; `GET /api/auth/2fa/status` | Core and ID duplicate controllers/services | React login challenge and admin profile API; identity gateway path is same `/api/auth/**` only if cutover toggled. ID has no proven equivalent backup-code/WebAuthn lifecycle in inspected controller. |
| Social OAuth `GET /api/auth/oauth/{provider}/url`; provider callback GET/POST and generic callback POST; linked identities GET; link POST | Core `OAuthController` / provider clients / external identity persistence | React auth API and OAuth callback page; legacy callers not found for linking. ID has no corresponding controller; this makes `/api/auth/**` cutover incomplete. |
| Trusted-device metadata/trust and list/revoke: `GET /api/auth/device-info`, `POST /api/auth/device-trust/trust`, `GET/DELETE /api/auth/trusted-devices[/{id}]` | Core `DeviceTrustController`, PostgreSQL `auth_trusted_devices` plus auth logic | React DeviceTrustPage/auth API and legacy adapter. ID lacks these routes; cutover breaks them. |
| Provider catalog/config/authorize/callback/linked/unlink: `/api/v1/identity/providers`, `/companies/{companyId}/providers`, `/providers` PUT, `/providers/{providerId}/authorize|callback`, `/linked`, `/linked/{identityId}` | Core `IdentityController` / `IdentityServiceImpl`; Redis OAuth state | No direct React auth caller confirmed; gateway sends `/api/v1/identity/**` to ID, where these routes were not found. Route compatibility failure. |
| Enterprise SSO administration/catalog/configuration/activation/enforcement, initiate/callback, identities/unlink, role mapping and SCIM credential management under `/api/v1/support/sso/**`, `/api/v1/company/{companyId}/sso/**`, `/api/v1/sso/**` | Core SSO controllers and app_sso tables | No React auth caller confirmed in targeted auth APIs. Gateway registry has no explicit SSO route; gateway reachability not verified and likely unavailable unless externally overridden. |
| SCIM `/api/v1/scim/v2/ServiceProviderConfig`, `/Users`, `/Users/{id}` (GET/POST/PATCH) | Core SCIM controller; app SSO identity/config storage | External IdP SCIM clients; gateway route not found. Exact SCIM provisioning/role mapping semantics need protocol test in later phase. |
| Internal ID `GET /internal/v1/identity/users/{id}`, `/users/by-email`; `POST /verify-token` | ID `InternalIdentityController` | Service-to-service callers; gateway marks internal. Direct network/service ingress policy is an ops verification item. |
| Public invite `GET /api/invitations/{token}/validate`; company invite `GET /api/company/invitations/verify`, `POST /api/company/invitations/accept`, company-scoped invite create/list/resend/revoke | Core company controllers; `company_invitations` and membership writer | React invitation API and company management UI. `/api/company/**` gateway route not proven in route table excerpt; verify in complete deployment matrix. |
| Signup profile `POST /api/profile/initial-setup`; company signup `POST /api/company/register/send-otp`, `/verify-otp`, `/check-domain`, `/register` | Core profile/company registration, with separate company OTP flow | React registration and landing company-register APIs. Identity-service parity not present. |
| Company context `GET /api/company/my-memberships`, `/active-context`; `PUT/DELETE /api/company/active-context` | Core company/membership services; `company_members` and user/company data | Frontend company shell and role workspaces; treat selected company header/context as untrusted input and authorize membership server-side. |

**Matrix interpretation:** same contract path is not sufficient for compatibility: response envelope, cookies, CSRF, error codes, account states, JWT claims, device behavior, throttling and side effects must match. Gateway route selection is default configuration, not actual ingress proof. A complete verification deliverable for Phase 2 must capture every client caller with HTTP method, payload/response, auth mode, gateway route, target service, and deployment reachability; present inventory above is endpoint-family-complete for inspected auth controllers but not a packet capture/runtime proof.

## Canonical contract baseline for Phase 2 (proposed; not implemented)

1. **API:** one versioned auth contract with JSON request/response DTOs; successful body envelope `ApiResponse<T>` and failures `ErrorResponse{code,message,fieldErrors,correlationId}`. Generic login/recovery response prevents account enumeration. Use 400 validation, 401 unauthenticated, 403 authenticated but forbidden/state blocked, 409 idempotency/state conflict, 429 throttled with `Retry-After`, 5xx retryable service failure with correlation ID. Never expose provider errors, credential state, token hashes or internal exception detail.
2. **Tokens:** short-lived signed access JWT, explicit issuer/audience/subject/issued/expiry/JTI and minimal stable claims; pin accepted algorithms and key IDs, rotate signing keys. Refresh token opaque/random, only a keyed hash stored, single-use rotation with reuse detection and family/session revocation. Access token returned in response body; refresh token only `HttpOnly; Secure; SameSite=Strict` cookie scoped to auth path/domain policy. CSRF token/header required for cookie-authenticated state-changing refresh/logout; exact existing cookie attributes must be captured before client change.
3. **Session lifecycle:** refresh rotation and replacement/revocation must be one DB transaction with unique token hash and concurrency protection; session listing/revocation has authoritative DB state and bounded cache propagation. Password reset increments credential/session version and revokes all refresh families. Redis revocation entries expire no later than token expiry; Redis is not the durable authority.
4. **Account states:** canonical account states `PENDING_EMAIL`, `ACTIVE`, `LOCKED`, `SUSPENDED`, `DISABLED`, `DELETION_PENDING`, `DELETED`; map current `active`, `status`, lock/deleted/expiry columns explicitly before migration. Membership states are separate (`INVITED`, `PENDING`, `ACTIVE`, `SUSPENDED`, `REMOVED`). A valid identity never implies tenant membership or company authorization.
5. **Recovery and MFA:** one-time, purpose-bound, hashed challenges; short TTL, bounded attempts/resends, atomic consume, generic response and rate limit by account and network; reset + credential version/session revocation atomically committed. Prefer phishing-resistant WebAuthn/passkeys for strong MFA; email OTP is not an equivalent second factor. Step-up assertion must bind subject, session, purpose, tenant, expiry and nonce.
6. **Tenant context:** immutable principal subject/account ID. `X-Company-ID` is only a requested context selector; server resolves active membership and role for every request. Token tenant claims are hints only unless tightly bounded and refreshed/revoked on membership change. Provisioning is idempotent and emits durable events/outbox after commit.
7. **Federation:** OIDC Authorization Code + PKCE, exact redirect URI allowlist, transaction-bound unpredictable `state` and `nonce`, issuer/audience/signature validation, email verification policy, safe account linking requiring authenticated reauthentication. SAML needs signed assertions, audience/destination/recipient/clock validation and replay cache. SCIM uses independent high-entropy credentials, hashed-at-rest secrets, scoped tenants, rotation/revoke audit and idempotent external IDs.

## Authority and lifecycle map

| Capability | Authoritative owner today (evidence status) | Required Phase 2 authority contract |
|---|---|---|
| Password/account credential and account status | Core `users` is operational source under migration governance, but identity service has its own users table/writers; dual writer risk | One logical identity writer; temporarily core remains authoritative until measured cutover; ID becomes read-only/adapter until explicit cutover gate. |
| Refresh sessions | Core and ID each define `auth_refresh_tokens` and issue/revoke flows | One owner/store and one rotation/reuse/revocation semantics; no dual issuance. |
| OTP/recovery/MFA challenge | Redis in core for transient challenge; ID PostgreSQL `auth_otp_challenges`; separate implementations | A single challenge service contract; durable audit metadata, only hashed secrets, Redis may hold bounded ephemeral challenge only if replay-safe. |
| Social identities | Core `external_identities` plus ID duplicate table; core OAuth service | Single provider-subject identity mapping writer; unique (issuer, subject) and no email-only linking. |
| Enterprise SSO / SCIM | Core SSO subsystem and app_sso schema | SSO service/core remains owner until separate extraction; gateway exposure and tenant isolation proven first. |
| Trusted devices | Core only | Core owns until a replacement has equivalent issuance, revocation and login semantics. |
| User profile/onboarding | Core `users` JSONB migrated from retired tables; profile service may serve APIs | Identity owns only immutable identity attributes; profile/company data remain their domains. Provision through versioned, idempotent contracts. |
| Companies, membership and roles | Core company/membership services and shared core schema | Company service owns tenant and membership; IAM owns permissions/role policy; identity issues principal, never self-asserts tenant authority. |
| Audit evidence | Core append-only/hash-chain platform audit; ID `auth_audit_events` separate non-chain table | Auth event schema must retain correlation and chain/integrity guarantees; no dual incomplete audit paths. |

**Lifecycle:** account proof/registration → pending or active identity per verified policy → optional MFA enrollment → company registration and owner membership provisioning → invite creates pending membership → accept with verified identity/token/company binding → active membership/context → each request rechecks principal and membership policy → credential reset/disable or membership removal revokes session/token context → deletion workflow retains legally required audit evidence. Current source does not prove one atomic, cross-service lifecycle or an outbox-backed provisioning saga; treat that as a gap, not an implementation fact.

## Table inventory and disposition

Counts below are **source-defined** and require live catalog verification. Detailed columns mean the actual row/field set is defined by the named migration/schema; exhaustive column-by-column deployed catalog output is blocked by DB access. `Indefinite/unspecified` means no retention/cleanup policy was found in inspected schema/code, not a claim of legal retention.

### Target logical Auth inventory: 22 tables

The target is derived from the 24-row core inventory below. It excludes `integration_oauth_transactions` and `integration_wizard_sessions` because those serve third-party connected-app authorization/setup, not user authentication; they remain in their integration domain and retain their own lifecycle. It counts `users`, `auth_refresh_tokens`, and `external_identities` once each despite duplicate identity-service schema copies. It does not add `auth_otp_challenges`: ephemeral OTP state uses the existing bounded Redis challenge facility, with durable security events sent through shared audit infrastructure. Identity-service `auth_audit_events` is not retained as an independent logical table; auth events reuse the existing append-only audit platform and preserve integrity. No event may be silently dropped.

| Target logical table | Owner / disposition | Retention or integrity requirement |
|---|---|---|
| `users` | Identity authority; KEEP once | Account lifecycle/deletion policy; typed security fields |
| `companies` | Company domain; KEEP | Company lifecycle policy |
| `company_members` | Company domain; KEEP | Preserve membership history needed for audit/access decisions |
| `company_invitations` | Company domain; KEEP | Hashed token, expiry/revoke, bounded cleanup |
| `company_role_permissions` | IAM policy owner; KEEP/reuse | No duplicate auth role store; policy history |
| `auth_refresh_tokens` | Identity authority; KEEP once | Expired credential purge plus revocation evidence window |
| `auth_trusted_devices` | Identity authority; KEEP | Immediate revoke, expiry and policy-based purge |
| `authenticators` (proposed) | Identity authority; ADD only after MFA contract approval | Per-user WebAuthn/passkey or TOTP credential metadata; protect public keys/secrets appropriately, support revoke/rotation, never store recoverable TOTP secrets plaintext |
| `external_identities` | Identity authority; KEEP once | Issuer/subject uniqueness; audit unlink |
| `identity_provider_configurations` OR `app_sso_configurations` | SSO owner; consolidate into one canonical configuration capability/table | Reconcile consumers, secrets and data before consolidation; encrypt/rotate secrets |
| `app_sso_auth_transactions` | SSO owner; KEEP | One-use state and short TTL/purge |
| `app_sso_federated_identities` | Identity authority; KEEP | Issuer/subject uniqueness and account lifecycle |
| `app_sso_role_mappings` | SSO + IAM; KEEP | Audit changes and retain mapping provenance |
| `app_sso_scim_credentials` | SSO owner; KEEP | Hash secrets; rotate/revoke audit |
| `app_sso_audit_ledger` | Shared audit owner; conditionally KEEP as SSO-specific ledger | Link/anchor to shared chain; if duplicative, merge events into shared audit and count one logical audit capability |
| `email_domain_classifications` | Screening owner; KEEP | Source provenance and refresh/version policy |
| `account_screening_cases` | Screening owner; KEEP | Privacy/legal retention and appeal policy |
| `account_screening_findings` | Screening owner; KEEP | Minimize PII; explicit FK and retention rules |
| `iam_step_up_authorizations` | IAM + identity contract; KEEP | Short TTL, one-use, purpose/session/tenant binding |
| `app_audit_chain_partitions` | Shared audit infrastructure; REUSE | Preserve chain partition continuity |
| `app_audit_platform_events` | Shared audit infrastructure; REUSE for Auth events | Append-only integrity verification and retention |
| `app_audit_integrity_checkpoints` | Shared audit infrastructure; REUSE | Retain checkpoints for verifiability of retained chain |

**Count rule:** the target comprises 22 logical tables including one proposed `authenticators` table because current user-level 2FA flags do not provide a first-class credential lifecycle for phishing-resistant MFA. The provider configuration slot is one logical table even if the repository has two candidate physical tables. If both prove to have distinct non-overlapping responsibilities, the logical count can be 23. Any 24th Auth table requires evidence that its capability cannot safely reuse an existing relational table, bounded Redis TTL state, or shared audit. The proposed table is not authorization to implement it in Phase 1. Do not drop physical tables until live row counts, consumers, backups, migration history and rollback are verified.

### Core schema: 24 auth or directly auth-adjacent tables

| Table | Purpose / key dependencies | Writer; retention observed | Recommendation |
|---|---|---|---|
| `users` | Principal, credentials, state, profile/security/onboarding JSONB | Core auth/profile paths; durable account lifetime | KEEP; REDESIGN structured identity fields and constrain JSONB domains |
| `companies` | Tenant identity/owner linkage | Company registration/service | KEEP, company authority |
| `company_members` | user-company membership/role/status | Company membership service | KEEP, company authority; unique active membership invariants |
| `company_invitations` | Pending tenant membership proof | Company invitation service | KEEP; hash token, expiry and purge policy |
| `company_role_permissions` | tenant role-to-permission mapping | Company/IAM policy paths | KEEP; standalone IAM governance excluded |
| `auth_refresh_tokens` | Hashed refresh/session family, expiry and revocation | Core auth currently; expired token scheduled purge | KEEP; sole writer and rotation/reuse semantics |
| `auth_trusted_devices` | Hashed remembered-device credential linked to user | Core device-trust service; no cleanup observed | KEEP; expiry/revocation retention required |
| `external_identities` | Provider issuer/subject to user link | Core OAuth; ID also has duplicate table | KEEP; MERGE ownership with ID duplicate, unique issuer+subject |
| `identity_provider_configurations` | Older provider/OIDC configuration | Core identity provider service | MERGE/REMOVE only after consumers and secret/config migration proven against app_sso |
| `integration_oauth_transactions` | Connected third-party app OAuth state | Integration flow; distinct from login | KEEP outside core login scope; short expiry and cleanup verification |
| `integration_wizard_sessions` | Connected integration setup wizard | Integration flow | KEEP outside core login scope; retention/expiry verify |
| `app_sso_configurations` | Tenant SSO provider configuration | Core SSO administration | KEEP; assess overlap with `identity_provider_configurations` |
| `app_sso_auth_transactions` | SSO login transaction/state | Core SSO | KEEP; short-lived, replay-safe cleanup required |
| `app_sso_federated_identities` | Federated principal mapping | Core SSO | KEEP; unique issuer/subject, ownership alignment |
| `app_sso_role_mappings` | IdP group/claim-to-tenant role mapping | Core SSO/IAM boundary | KEEP; least privilege and immutable audit |
| `app_sso_scim_credentials` | SCIM client credentials | Core SSO | KEEP; store only secret hash, rotation/revoke/audit |
| `app_sso_audit_ledger` | SSO changes/auth events | Core SSO audit | KEEP; retention/integrity policy and immutable access |
| `email_domain_classifications` | Domain screening/enrichment | Screening/company workflows | KEEP outside login credential domain; owner/retention classify |
| `account_screening_cases` | Signup/account risk review case | Screening service | KEEP; explicit privacy retention/appeal policy |
| `account_screening_findings` | Screening evidence/findings | Screening service | KEEP; foreign key, minimized evidence and retention |
| `iam_step_up_authorizations` | High-risk action step-up authorization | Core IAM/auth integration | KEEP; short TTL, one-use, purpose/session/tenant binding |
| `app_audit_chain_partitions` | Audit-chain partition metadata | Core audit platform | KEEP; chain continuity governs retention |
| `app_audit_platform_events` | Platform audit events | Core audit platform | KEEP; append-only, hash chain; retention cannot break verification |
| `app_audit_integrity_checkpoints` | Chain integrity checkpoint evidence | Core audit platform | KEEP; preserve immutable verification checkpoints |

The above 24 includes five screening/audit/tenant lifecycle tables and two connected-app integration tables because they directly interact with signup, identity federation, tenant provisioning or auth audit. It excludes unrelated IAM governance tables.

### Identity-service schema: 5 definitions

| Table | Defined structure/dependencies | Writer; retention observed | Recommendation |
|---|---|---|---|
| `users` | `id`, names, email, password, credential_version, role, active/status, 2FA flag, expiry, timestamps | Identity auth; shared duplicate of core `users`; account lifetime | MERGE/REMOVE duplicate physical authority after no-dual-writer cutover; never discard credential/version data |
| `auth_refresh_tokens` | id/user_id/session_id/token_hash/expiry/revocation/replacement/IP/agent; user FK cascade; unique token hash; user and user-session indexes | Identity auth; expired-row scheduled purge | MERGE physical ownership with core equivalent after field/constraint parity review |
| `external_identities` | id/user_id/provider/provider_subject/issuer/provider_email/timestamps; unique provider-subject, user FK/index | Identity service; duplicate of core | MERGE ownership; preserve provider subject and issuer uniqueness |
| `auth_otp_challenges` | user/email/purpose/challenge hash/code hash/expiry/consume/send/attempt/resend/timestamps; nullable user FK cascade; checks 0–5 attempts, 0–3 resends; lookup/expiry/hash indexes | Identity auth; expired/consumed older than 2 days cleanup | MERGE capability with core challenge implementation only after parity; ADD durable single-use semantics if missing |
| `auth_audit_events` | type/email/outcome/details/IP/time; raw email, no FK or chain/index in baseline | Identity auth; no retention found | MERGE into approved auth audit model only after preserving core chain requirement, minimizing PII and defining retention |

### Retired tables in core V1_53: 17

V1_53 drops `user_preferred_job_titles`, `work_modes`, `locations`, `employment_types`, `user_job_preferences`, `user_career_goals`, `user_experience_profiles`, `user_profiles`, `user_onboarding_progress`, `company_onboardings`, `company_registration_drafts`, `company_registration_email_verifications`, `role_activation_profiles`, `iam_user_security_profiles`, `oauth_states`, `identity_login_states`, `auth_password_reset_tokens`. V1_52 backfills profile/experience/career-goal/preferences/onboarding/registration draft into JSONB on `users` (company registration draft also relates to company owner); role activation into membership pending/activation data; IAM security profile into `users.security_profile`. OAuth/login/password reset transient state is replaced by Redis/core services in source. Email verification rows have no clearly evidenced durable backfill target; disposition/retention and row-count reconciliation are required before any production deletion. Static source search found active user security profile repository accessing `users.security_profile`, not the retired IAM table.

**Consolidation verdict:** migration scripts show intended transformations, not proof of production application or preservation. V1_52 row-count/checksum/data-equivalence evidence and V1_53 post-drop orphan/reference verification must be obtained from a read-only production-like DB before declaring complete. The current migration working tree contains later V1_55–V1_63 changes; installed history is unknown.

## Storage, TTL and audit lifecycle observations

| Store/key family | Observed lifecycle | Risk / decision |
|---|---|---|
| Redis OTP challenge | `hirr:auth:*` ephemeral, configured default 300 seconds; cooldown 60s, five tries; atomic Lua consume observed | Ensure namespace/key schemas, cluster atomicity and deployment TTL/config captured; never place reusable plaintext OTP |
| Redis password reset | `hirr:auth:pwd_reset:*`, 15-minute TTL and 60-second cooldown | Bind opaque token hash to account/purpose, one-use and DB update/session revocation transaction |
| Redis OAuth state | `hirr:auth:oauth_state:*`, 5-minute TTL and browser binding | Must bind provider, redirect, PKCE verifier, state and OIDC nonce; validate one-time atomic consume |
| Redis JWT blacklist | `hirr:blacklist:jwt:*`, TTL bounded to remaining access token lifetime | Redis outage behavior and multi-node consistency must be explicit; DB/session revocation remains authoritative |
| Redis session revoked | `hirr:session:revoked:*`, fixed 24-hour TTL observed | Fixed TTL can underlive longer tokens or outlive shorter ones; derive from credential expiry/version and define fail-safe outage behavior |
| PostgreSQL refresh rows | Core and ID implementations schedule expired-row cleanup | Keep audit-safe revocation metadata for defined period, purge only expired irrecoverable credential data |
| ID OTP rows | expires/consumed fields, daily cleanup after 2 days | Align with core Redis challenge contract; metrics and deletion proof |
| Audit/SSO/trusted/screening | no comprehensive uniform retention was found | Define privacy/legal schedule and immutable-chain retention; never truncate chain without signed checkpoint |

## Duplicate behavior, gaps and Phase 1 decisions

1. **Dual auth ownership:** core and ID both register passwords/login/OTP/MFA/refresh/recovery/me/session/logout endpoints and define users, refresh and external-identity tables. No single authoritative writer is established. This is a cutover blocker.
2. **Incomplete cutover parity:** ID route set has no social OAuth or trusted devices; provider linking route path is routed to ID but is implemented only in core. Default auth route currently avoids this by routing to core.
3. **SSO/SCIM ingress gap:** SSO/SCIM controllers are core-owned but explicit gateway routes are absent in the inspected registry. Confirm any route overrides/ingress bypass before deployment claims.
4. **Challenge storage divergence:** core Redis challenge state vs ID PostgreSQL OTP challenge state creates different persistence, replay, retention and outage semantics.
5. **Account shape divergence:** `active`, `status`, expiry, role and credential version are not evidenced as a canonical shared state machine. Normalize without treating membership as identity state.
6. **Audit fragmentation:** core chained audit infrastructure and ID raw-email audit rows have different integrity/PII/retention characteristics. Identity events must not bypass chain policy.
7. **Federation configuration overlap:** `identity_provider_configurations` vs `app_sso_configurations` may duplicate provider configuration. Do not merge solely by name; inventory clients, secrets, issuer/tenant uniqueness and consumers first.
8. **Migration uncertainty:** the V1_52 backfills/V1_53 drops are source-verifiable only. Email verification retirement lacks clear destination. Production catalog/history and data checks are blocked.
9. **Security/performance proof absent:** no load/latency, isolation, race, abuse, token replay, key rotation, provider validation, restore, Redis outage, or audit-chain continuity measurements were run. Avoid claiming absence/presence beyond inspected paths.

## Phase 2 prerequisites, dependencies and measurable gates

| Phase 2 workstream | Dependency | Exit gate (measurable evidence) |
|---|---|---|
| Deployment baseline | Read-only DB role, approved target DB, deployment manifests/secrets reference without exposing secrets | `pg_catalog` inventory exact schema/table/column/constraints/index/FK; `flyway_schema_history` versions, checksums, success flags; reconcile with migration files and row counts. No write statements. |
| Contract freeze | Complete endpoint/caller route capture and owner sign-off | Every endpoint has method/path/auth mode/payload/error/cookie/CSRF/owner/gateway target; 100% caller mappings; contract tests pass for both clients and gateway. |
| Authority model | Baseline and duplicate mapping | Named single writer per capability/table; no concurrent credential writers; documented temporary core authority and rollback path. |
| Migration reconciliation | V1_52/V1_53 live evidence, row counts/backup restore point, retired email verification disposition | Per-source/destination counts and checksums match; zero orphaned identity/membership/token refs; no V1_53 data loss; later V1_55–63 history reconciled. |
| Security profile / ASVS mapping | Frozen contract and threat model | ASVS 5.0 L2 control matrix with evidence; no critical/high findings in auth flows; all sensitive endpoints rate-limited and audited; secret scans clean. |
| OAuth/OIDC and MFA | Provider registry, callback inventory | RFC9700 controls proven (PKCE S256, exact redirect allowlist, one-use state, issuer/audience/nonce/signature validation, refresh rotation/reuse detection); phishing-resistant MFA roadmap and recovery assurance documented. |
| Tenant provisioning | Owner-approved identity/company contract | Idempotent provisioning replay yields one user/company/membership; tenant-context negative tests show zero cross-tenant access; deprovision/session invalidation bounded and measured. |
| Reliability/performance | Test environment equivalent, observability, Redis/Postgres fault injection | p95/p99 authentication, refresh and MFA latency meet agreed SLO under target concurrency; race tests show one refresh winner; provider/Redis/DB outage behavior bounded and observable; restore/chain verification drills pass. |
| Cutover gate (later phase only) | All preceding gates, shadow comparison and rollback plan | Core/ID behavior parity for 100% contract cases; shadow discrepancies zero unexplained; staged rollout and rollback exercised. No cutover in Phase 1. |

## Phase 1 completion and readiness

**Documentation/source audit:** complete for checked-out source endpoint families, source schema definitions and migration intent. **Live-schema portion:** blocked. **Phase 2 readiness:** ready to begin planning/contract freeze with the **21–23 logical Auth table constraint (target 22)** applied to design decisions and to request approved read-only DB access; **not ready** for destructive migration validation, identity cutover, or claiming a deployed database table count. Required next evidence: read-only deployed PostgreSQL catalog and Flyway history, ingress/deployment route map, full endpoint client capture, and V1_52/V1_53 reconciliation queries reviewed before execution. No SQL was executed.
