# Acceptance Checklist — Module 17: Fine-Grained Authorization, Permission Policies & Access Enforcement
**Phase 4: Core Support Service Foundations & Identity**

| Check Item | Requirement Description | Verification Method | Status | Evidence / Notes |
|:---|:---|:---|:---:|:---|
| **AC-17-1** | Existing authentication & authorization audit completed | Codebase & SecurityConfig inspection | `PASS` | Audited Spring Security, `UserPrincipal`, `JwtAuthenticationFilter`, method security, tenant services |
| **AC-17-2** | Canonical identity & Module 16 support roles reused | Database schema & foreign key audit | `PASS` | Evaluates live assignments from `support_role_assignments` referencing canonical `users` table |
| **AC-17-3** | Fine-grained permission model with stable identifiers | `support-authorization-policy-registry.json` & catalog | `PASS` | Defined 18 permissions across 8 domains (`support.<domain>.<action>`) with sensitivity ratings |
| **AC-17-4** | Explicit role-to-permission mapping hierarchy | Service & cross-tabulation matrix | `PASS` | 7 roles mapped (Agent, Specialist, Manager, Admin, Auditor, Admin, SuperAdmin) totaling 82 mappings |
| **AC-17-5** | Fail-closed & deny-by-default enforcement | Service unit tests | `PASS` | Unknown permissions or unmapped roles immediately denied; recorded in denial log |
| **AC-17-6** | Immediate revocation and suspension enforcement | Service tests & live query boundary | `PASS` | Suspended and revoked assignments fail closed on request, without relying on JWT expiration |
| **AC-17-7** | Multi-tenant company scope & IDOR protection | Resource evaluation tests | `PASS` | Agents with `COMPANY` scope are rejected when attempting to access tickets of foreign companies |
| **AC-17-8** | Spring Security `@PreAuthorize` evaluator bean | SecurityEvaluator component | `PASS` | `@Component("supportSecurity")` provides SpEL expressions like `@supportSecurity.hasPermission(...)` |
| **AC-17-9** | Database migration script & DDL synchronization | Flyway script `V233_1` + `schema.sql` | `PASS` | Tables `support_permissions`, `support_role_permissions`, and `support_access_denials` created |
| **AC-17-10** | Backend REST controller endpoints | MockMvc tests | `PASS` | `/api/v1/support/authorization/*` protected under `ADMIN` / `SUPER_ADMIN` |
| **AC-17-11** | Administrative governance UI & simulator console | Frontend app & test suite | `PASS` | UI in `frontend/app/admin/authorization-governance/` with 4 KPIs, 5 tabs, and diagnostic simulation |
| **AC-17-12** | Admin portal navigation wiring | Admin shell router & navigation | `PASS` | Wired into `frontend/app/admin/index.html` and `script.js` |
| **AC-17-13** | Automated backend & frontend test coverage | JUnit & Node test suites | `PASS` | 15 backend tests (10 service + 5 controller) and 5 frontend component tests passing green |
| **AC-17-14** | Module 18 extension points prepared | Interface & scope definitions | `PASS` | `TEAM` scope placeholder and organizational resolver hooks prepared without premature implementation |

