# Acceptance Checklist — Module 18: Support Team Membership, Organizational Scope & Agent Access Management
**Phase 4: Core Support Service Foundations & Identity**

| Check Item | Requirement Description | Verification Method | Status | Evidence / Notes |
|:---|:---|:---|:---:|:---|
| **AC-18-1** | Existing identity & organizational structures audited | Codebase audit | `PASS` | Reused canonical `users` table; decoupled customer `CompanyTeam` from internal `SupportTeam` |
| **AC-18-2** | Canonical user identity integration | Foreign key check | `PASS` | Support team members and managers reference canonical `users(id)`; zero duplicate user records |
| **AC-18-3** | Support team lifecycle & status transitions | Service unit tests | `PASS` | `ACTIVE <-> INACTIVE`, `ARCHIVED` (terminal); verified by `testTeamStatusLifecycleAndArchive` |
| **AC-18-4** | Organizational scope boundary validation | Scope matching tests | `PASS` | `GLOBAL` vs `COMPANY` scope enforced; company scope requires non-blank `scopeId` |
| **AC-18-5** | Team membership lifecycle & duplicate prevention | Service unit tests | `PASS` | `ACTIVE <-> SUSPENDED`, `REMOVED` (terminal); duplicate active memberships strictly blocked |
| **AC-18-6** | Separation of duties & Module 17 permission decoupling | Scope evaluation tests | `PASS` | Team membership alone does not grant permissions; requires active Module 16/17 role & permission |
| **AC-18-7** | Database migration script & schema update | Flyway `V234_1` + `schema.sql` | `PASS` | Created `support_teams`, `support_team_memberships`, `support_team_audit_log` with unique constraints |
| **AC-18-8** | Backend REST controller endpoints | MockMvc tests | `PASS` | `/api/v1/support/teams/*` protected under `ADMIN` / `SUPER_ADMIN` in `SecurityConfig` |
| **AC-18-9** | Support Organization & Team Management Center UI | Frontend app & test suite | `PASS` | Implemented in `frontend/app/admin/team-governance/` with 4 KPIs, 4 tabs, drawer, and modal |
| **AC-18-10** | Admin portal navigation integration | Admin shell & router | `PASS` | Wired into `frontend/app/admin/index.html` and `script.js` |
| **AC-18-11** | Immutable team audit logging | Audit service & test | `PASS` | `support_team_audit_log` records creations, updates, member status changes with reason and actor |
| **AC-18-12** | Automated backend & frontend test coverage | JUnit & Node test suites | `PASS` | 15 backend tests (10 service + 5 controller) and 5 frontend component tests passing green |
| **AC-18-13** | Strict scope boundary & Module 19 handover | Architecture review | `PASS` | Module 18 implemented strictly; Module 19 (Customer Verification) paused awaiting user prompt |

