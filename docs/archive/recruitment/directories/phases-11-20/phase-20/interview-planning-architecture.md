# Module 20 — Interview Planning Architecture

## 1. Architecture Overview
Module 20 establishes a decoupled, multi-tiered interview planning and interviewer assignment engine for HirrApp. It separates the declarative blueprint of how candidates are evaluated (`InterviewPlan` and `InterviewPlanRound`) from the operational scheduling instance (`Interview`), and establishes first-class multi-interviewer assignment capabilities (`InterviewAssignment`).

```
 +-------------------------------------------------------+
 |                 InterviewPlan                         |
 |  - companyId (Tenant isolation)                       |
 |  - jobId (Optional job-specific template)             |
 |  - status (DRAFT -> ACTIVE -> ARCHIVED)               |
 +---------------------------+---------------------------+
                             | 1:N
                             v
 +-------------------------------------------------------+
 |               InterviewPlanRound                      |
 |  - sequenceOrder (1, 2, 3...)                         |
 |  - roundType (RECRUITER_SCREEN, TECHNICAL, etc.)      |
 |  - expectedDurationMinutes (e.g. 45, 60 min)          |
 |  - isRequired (true/false)                            |
 |  - objective & evaluationTemplateKey                  |
 +---------------------------+---------------------------+
                             | Instantiated via planning
                             v
 +-------------------------------------------------------+
 |                    Interview                          |
 |  - application (JobApplication reference)             |
 |  - companyId (Tenant isolation)                       |
 |  - planId & planRoundId                               |
 |  - scheduledAt, durationMinutes                       |
 |  - status (SCHEDULED, COMPLETED, etc.)                |
 +---------------------------+---------------------------+
                             | 1:N
                             v
 +-------------------------------------------------------+
 |               InterviewAssignment                     |
 |  - interviewer (User entity reference)                |
 |  - role (LEAD, PANEL_MEMBER, TECHNICAL_EVALUATOR...)  |
 |  - status (ASSIGNED, CONFIRMED, DECLINED, REASSIGNED) |
 |  - reassignmentReason & notes                         |
 +-------------------------------------------------------+
```

---

## 2. Component Design & Layering

### 2.1 Domain Layer
1. **`InterviewPlan`**:
   - Represents either a reusable corporate hiring loop or a job-specific customized interview process.
   - Enforces lifecycle states: `DRAFT`, `ACTIVE`, `ARCHIVED`. Plans can only be activated when at least one round is configured.
2. **`InterviewPlanRound`**:
   - Represents a specific step in the hiring process.
   - Specifies ordered execution (`sequenceOrder`), structured classification (`InterviewRoundType`), expected duration, and evaluation criteria.
3. **`InterviewAssignment`**:
   - Multi-interviewer assignment entity eliminating legacy unstructured string/JSON fields.
   - Enforces uniqueness per `(interview_id, interviewer_id)` to prevent duplicate assignments.
   - Maintains explicit audit trails for reassignments (`reassignmentReason`).

### 2.2 Service Layer (`InterviewPlanService`)
- Central orchestrator enforcing tenant isolation, validation rules, sequence integrity, eligibility checks, and transaction boundaries (`@Transactional`).
- Integrates with `ApplicationLifecycleEngine` to transition applications from `SCREENING` or `SHORTLISTED` to `INTERVIEW` upon round planning.

### 2.3 API Layer (`InterviewPlanningController`)
- Secures endpoints via Spring Security `@PreAuthorize` restricting operations to authorized recruitment roles (`RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `COMPANY_ADMIN`, `ADMIN`).
- Implements tenant resolution via JWT `UserPrincipal` and verified `CompanyMember` association.

---

## 3. Strict Boundary Compliance & Non-Functional Requirements
- **Tenant Isolation**: All database operations scope explicitly by `companyId`. Cross-tenant plan access or candidate assignment throws `ResourceNotFoundException` / `UnauthorizedException`.
- **Zero AI Rule**: All round sequencing, durations, and interviewer assignments are deterministic, user-controlled business operations.
- **Future Integration Boundaries**:
  - Calendar synchronization and busy/free slot calculation are deferred to Modules 21 & 22.
  - Scorecard grading and feedback rubrics are deferred to Module 23.
  - Final hiring decisions and offer dispatch are deferred to Module 24.

