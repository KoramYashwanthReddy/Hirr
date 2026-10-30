# Module 20 — Initial Interview Planning & Interviewer Assignment Audit Report

## 1. Executive Summary & Audit Context
As part of the HirrApp enterprise recruitment platform modernization, Module 20 establishes a centralized, structured, and auditable interview-planning and interviewer assignment architecture. This audit evaluates the pre-Module 20 baseline, identifies architectural gaps, defines strict domain boundaries, and outlines the implementation blueprint.

Prior to Module 20:
- The `interviews` table existed primarily as a flat execution record with ad-hoc attributes (`round`, `interview_type`, `scheduled_at`, `duration_minutes`, `interviewer_name`, `interviewer_email`, `additional_interviewers_json`).
- Interview rounds were unlinked from formal job-level templates or standardized hiring plans.
- Multi-interviewer assignments lacked first-class entity representation, role designations (`LEAD`, `PANEL`, `TECHNICAL_EVALUATOR`, etc.), tracking status (`ASSIGNED`, `CONFIRMED`, `DECLINED`, `REASSIGNED`), or audit trails for reassignments.
- No formal tenant isolation checks existed to ensure interviewers belonged to the same company or tenant organization as the job application.

Module 20 introduces:
1. `InterviewPlan`: Reusable, company-scoped hiring plan templates optionally linked to specific `JobPosting` entities.
2. `InterviewPlanRound`: Sequenced, structured interview rounds specifying round type, duration, evaluation criteria, and requirement flags.
3. `InterviewAssignment`: First-class entity for assigning authorized panel members with explicit roles, status, and reassignment audit metadata.
4. Seamless integration with `JobApplication` and `ApplicationLifecycleEngine`, ensuring interviews are planned only when candidates are in permissible lifecycle stages.

---

## 2. Baseline Architecture & Codebase Discovery

### 2.1 Existing Interview Subsystem
The existing codebase contains:
- `com.hyrrapp.modules.interview.entity.Interview`: Holds individual interview scheduling instances.
- `com.hyrrapp.modules.interview.entity.InterviewRound`: Enum containing generic values (`HR`, `TECHNICAL`, `MANAGERIAL`, `FINAL`, `OTHER`).
- `com.hyrrapp.modules.interview.entity.InterviewStatus`: Enum containing lifecycle states (`SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `NO_SHOW`).
- `com.hyrrapp.modules.interview.service.InterviewService`: Basic scheduling operations.

### 2.2 Architectural Deficiencies Identified
1. **Absence of Interview Plans**: Hiring managers and recruiters had to invent interview steps ad hoc for every single candidate, causing inconsistency in evaluation processes.
2. **Lack of Ordered Sequences**: No mechanism existed to enforce round progression (e.g., Recruiter Screen -> Technical Assessment -> System Design -> Managerial -> Cultural/Final).
3. **Unstructured Multi-Interviewer Panels**: The existing `additional_interviewers_json` column stored unvalidated text, preventing referential integrity, availability verification, or structured panel tracking.
4. **Missing Eligibility Rules**: Interviewers were entered as strings or arbitrary IDs without verifying active user status or employer/tenant boundary alignment.

---

## 3. Scope Boundaries & Future Module Separation

To maintain strict modularity, Module 20 enforces unambiguous operational boundaries:
- **Module 20 Scope**:
  - Definition of `InterviewPlan` (Draft, Active, Archived).
  - Configuration of ordered `InterviewPlanRound` definitions with sequence numbers, durations, and objectives.
  - Creation of `Interview` instances linked to an application and an active plan/round.
  - Assignment of interviewers via `InterviewAssignment` with roles (`LEAD`, `PANEL_MEMBER`, `TECHNICAL_EVALUATOR`, `HIRING_MANAGER`, `OBSERVER`, `RECRUITER`) and reassignment audit logging.
  - Candidate application eligibility validation (matching tenant, active application, permissible lifecycle stage).
- **Out of Scope (Deferred to Future Modules)**:
  - Complex calendar conflict resolution & slot management (Deferred to Module 21).
  - External Google/Outlook calendar synchronization & webhook integrations (Deferred to Module 22).
  - Detailed scorecard submission, rubrics, and feedback grading (Deferred to Module 23).
  - Offer generation, background check triggers, and final hiring decisions (Deferred to Module 24).
  - AI-generated questions or automated scoring (Explicitly forbidden; strictly deterministic logic).

---

## 4. Implementation Strategy & Verification Plan

1. **Entities & Enums**: Introduce `InterviewPlan`, `InterviewPlanRound`, `InterviewAssignment`, `InterviewPlanStatus`, `InterviewRoundType`, `InterviewerAssignmentRole`, `AssignmentStatus`.
2. **Database Migration**: Safe, additive DDL in `schema.sql` and manual migration `V94_1__interview_planning_and_interviewer_assignment.sql`.
3. **Repository Layer**: JPA repositories with tenant-scoped query methods and uniqueness constraints.
4. **Service Layer**: Robust orchestration enforcing business validations, sequence checks, duplicate assignment prevention, and lifecycle checks.
5. **REST API**: Secure `/api/recruitment/interviews/plans` and `/api/recruitment/interviews/.../assign` endpoints.
6. **Frontend Adapter**: Vanilla JS API client adapter for recruiter UI integration.
7. **Automated Testing**: Comprehensive test suite covering plan lifecycle, round sequencing, assignment validation, IDOR prevention, and cross-tenant isolation.

