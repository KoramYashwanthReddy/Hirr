# Module 35 Acceptance Checklist: Agent Workload, Availability, Skills & Productivity Management

## 1. Domain & Architecture Invariants

- [x] **Canonical Workload Calculation**: Derives active counts dynamically from `support_tickets` matching non-terminal lifecycle states (`OPEN`, `IN_PROGRESS`, `PENDING_CUSTOMER`, `WAITING_EXTERNAL`).
- [x] **Discrete Presence State Engine**: Supports `AVAILABLE`, `BUSY`, `AWAY`, and `OFFLINE` states with status reasons and timestamped audit logs.
- [x] **Capacity Ceiling Controls**: Enforces configurable `maxCapacity` (1–50) with supervisor adjustment authority.
- [x] **Competency Taxonomy**: Establishes enterprise skills catalogue with proficiency gradations (`NOVICE`, `INTERMEDIATE`, `EXPERT`).
- [x] **Supervisor Skill Verification**: Differentiates between agent self-enrollment (`PROPOSED`) and supervisor certification (`VERIFIED`).
- [x] **Deterministic Recommendation Service**: Evaluates availability, remaining capacity slots, queue eligibility, and verified skill alignment with explainable scoring (0–100).
- [x] **Zero Direct Mutation**: Recommends candidates without directly altering ticket ownership; authoritative mutation remains in Module 33.
- [x] **Tenant Scope Isolation**: Prevents tenant-scoped agents from receiving cross-tenant assignments or appearing in unauthorized recommendations.

---

## 2. Database Migration & Schema Parity

- [x] `src/main/resources/db/manual/V248_1__support_agent_workload_availability_and_skills.sql` created.
- [x] Appended to `src/main/resources/db/schema.sql` with indices:
  - `idx_saa_status` on `support_agent_availability(status)`
  - `idx_saa_company` on `support_agent_availability(company_id)`
  - `idx_sas_agent` on `support_agent_skills(agent_user_id)`
  - `idx_sas_skill` on `support_agent_skills(skill_code)`
  - `idx_sah_agent` on `support_availability_history(agent_user_id, created_at DESC)`
- [x] Seed data initialized for standard skills and support staff (101, 102, 103, 104, 105).

---

## 3. Backend Implementation & Security Verification

- [x] DTOs implemented in `com.hyrrapp.modules.support.workload.dto`:
  - `AgentAvailabilityDto`, `UpdateAvailabilityRequest`, `UpdateCapacityRequest`
  - `SupportSkillDto`, `AgentSkillDto`, `AddAgentSkillRequest`, `VerifySkillRequest`
  - `AgentWorkloadDto`, `TeamWorkloadSummaryDto`, `AgentCandidateDto`, `AssignmentRecommendationDto`
- [x] Services implemented in `com.hyrrapp.modules.support.workload.service.impl`:
  - `AgentAvailabilityServiceImpl`
  - `AgentSkillServiceImpl`
  - `AgentWorkloadServiceImpl`
- [x] REST Controllers implemented in `com.hyrrapp.modules.support.workload.controller`:
  - `AgentAvailabilityController`
  - `AgentSkillController`
  - `AgentWorkloadController`
- [x] `SecurityConfig.java` updated to protect `/api/v1/support/manager/**` and `/api/v1/support/skills/**`.

---

## 4. Frontend Workspace & Supervisor Dashboard

- [x] API client updated in `frontend/app/admin/support-tickets/api.js` with complete availability, skills, workload, and recommendation functions.
- [x] Agent Presence & Capacity header widget in `index.html` with real-time status switcher and capacity indicator.
- [x] Team Workload & Skills tab (`tab-team-workload`) with team summary KPI cards, agent roster table, capacity bars, skills catalogue, and self-enrollment form.
- [x] Recommendation helper button (`🤖 Get Recommendation`) integrated into ticket transfer modal with one-click application.
- [x] Dynamic script logic wired in `frontend/app/admin/support-tickets/script.js`.

---

## 5. Automated Testing Verification

- [x] Frontend Governance Tests: 19/19 passing (`frontend/tests/agent-workload-availability-governance.test.mjs`).
- [x] Full Frontend Regression Suite: 78/78 passing across all support tests.
- [x] Backend Unit & Integration Tests:
  - `AgentAvailabilityServiceTest` (7/7 tests passing)
  - `AgentSkillServiceTest` (6/6 tests passing)
  - `AgentWorkloadServiceTest` (5/5 tests passing)
  - `AgentWorkloadControllerTest` (6/6 tests passing)

