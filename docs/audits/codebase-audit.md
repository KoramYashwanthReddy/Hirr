# Codebase audit

**Scope:** backend, services, frontend, persistence/configuration, security boundaries, and documentation.  
**Evidence date:** 2026-11-11.  
**Method:** static inventory and source/configuration review. Tests and builds were not run.

## Executive summary

The repository combines a large Spring Boot core application, a Maven reactor of domain services, and a web client with both static role workspaces and a Vite/TypeScript application. The main risks are overlapping ownership between the core and services, configuration drift, fragmented frontend API access, a large HTML rendering surface, and stale documentation. This audit records source-level evidence and recommended work; it does not certify runtime behavior, test status, deployment health, or dependency vulnerability status.

## Inventory

| Area | Observed footprint | Source |
|---|---:|---|
| Core backend | 6,817 Java files; 433 controller classes | `src/main/java` |
| Service reactor | 15 declared service projects plus a template | `services/pom.xml`, `services/` |
| Core domain packages | 43 packages under `com.hyrrapp.modules` | `src/main/java/com/hyrrapp/modules` |
| Frontend workspaces | 12 role/product areas | `frontend/app` |
| Frontend source | 1,452 JavaScript, HTML, and CSS files | `frontend/` |
| SQL resources | 236 SQL files | `src/main/resources/db` |
| Documentation before cleanup | 3,232 Markdown files | `docs/` |

Counts are an inventory, not a quality metric. Generated `target` output is excluded by repository ignore rules.

The service reactor declares gateway, common, identity, company, profile, jobs, applications, interview, social, messaging, notification, billing, recommendation, search, and governance projects. The UI includes user, recruiter, company owner/admin, hiring manager, interviewer, individual poster, platform admin, superadmin, integration, and onboarding areas. The exact production route and data ownership of each service must be verified from the active deployment configuration.

## Findings

### P1 â€” Personal/default runtime credential configuration

`src/main/resources/application.yaml` has a personal mailbox as the default mail username. Move this to environment-only configuration, use a neutral sender identity where a default is needed, and validate credentials at startup when mail is enabled. Never print the value in logs or documentation.

### P1 â€” Broad Content Security Policy allowances

`src/main/java/com/hyrrapp/config/SecurityConfig.java` allows inline/evaluated scripts and broad HTTPS sources. Inventory the actual script and provider origins, move scripts to nonce/hash-protected resources, narrow the allowlist, and verify payment flows independently.

### P1 â€” HTML rendering needs a systematic safety review

Static search found 3,444 `innerHTML` assignments under `frontend/app`. This count is a review signal, not proof of an exploit: some sites may use trusted templates or escaped data. Audit data flow from API/user input to each sink, define shared escaping/sanitization rules, and add regression coverage for stored and reflected content.

### P1 â€” Database initialization ownership is unclear

The core config uses Hibernate validation and Spring SQL initialization with `db/schema.sql`, while manually applied versioned SQL files live in `src/main/resources/db/manual`. Confirm the production migration authority, prevent unexpected schema replay during startup, and document clean-install, upgrade, and rollback behavior.

### P2 â€” Core and service ownership overlap

The core has hundreds of controllers and many of the same domains represented in the service reactor. Maintain a route-to-owner map covering gateway route, service, database owner, event contract, fallback path, and operational owner. Enforce that map through deployment configuration and contract checks.

### P2 â€” Frontend request handling is fragmented

Shared clients exist in `frontend/js/api` and `frontend/js/core`, while feature/workspace code also contains 1,566 direct `fetch` call matches. Standardize authentication, retries, error normalization, uploads/downloads, and correlation IDs on one supported client, migrating workspace by workspace.

### P2 â€” Frontend stacks need route ownership

Static HTML/JavaScript workspaces coexist with `frontend/src` and Vite/TypeScript. Define route ownership and shared auth/API state, then migrate incrementally with parity checks. Avoid adding a third UI pattern.

### P2 â€” Existing event examples need contract validation

Legacy event schema copies must be checked against runtime producers before reuse. One example included a verification-token field; such values must not enter event payloads or public documentation. The old copies were removed during this refresh.

### P2 â€” Documentation drift

Before this refresh, `docs` held 3,232 Markdown files, including deep archive and module/phase/milestone-numbered trees. The old root README had missing links and unverified build/test claims. The maintained docs now use a canonical catalog and six maintained files per feature, including a textual and visual flow guide.

### P3 â€” Backlog comments need triage

A static search found 132 `TODO`, `FIXME`, and `XXX` matches across Java and JavaScript. Deduplicate, assign real work to tracked issues, and do not treat comments alone as confirmed defects.

## Security and configuration controls

- Authentication and method authorization use Spring Security/JWT. Review public allowlists whenever endpoint mappings change.
- Keep tenant authorization server-side for reads, writes, exports, jobs, caches, and service boundaries.
- Reject internal requests when the service key is absent; strip untrusted internal headers at public ingress.
- Keep `.env` local and ignored. Inject consistent JWT/internal keys into every participating process using a secret store in deployed environments.
- Verify webhook signatures, freshness, replay protection, and idempotency before applying side effects.
- Keep secrets, tokens, and sensitive personal data out of source, logs, audit metadata, and docs.

## Release evidence still required

This audit did not run tests. Before release, record the commit and results for core Maven checks, service reactor checks, frontend tests/build, clean and upgrade migration checks, authorization/tenant tests, secret scanning, dependency analysis, and compose health checks. CI workflows under `.github/workflows/` define automated checks. Do not claim a check passed without current, reproducible evidence.

## Priority order

1. Remove personal/default runtime credential values and validate enabled integrations.
2. Narrow CSP and audit HTML sinks.
3. Select one production migration path and verify upgrades.
4. Publish and enforce service/route/data ownership.
5. Standardize frontend API access and route ownership.
6. Make release evidence reproducible and keep claims tied to CI results.
