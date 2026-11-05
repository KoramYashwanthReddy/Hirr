# Module 20 — Data Model & Schema Contracts

## 1. Relational Schema Architecture

Module 20 introduces three dedicated database tables and extends the core `interviews` table with plan linkage columns.

### 1.1 Extended `interviews` Table
Columns added:
- `plan_id` (`BIGINT`, Nullable): Foreign reference to the originating `interview_plans(id)`.
- `plan_round_id` (`BIGINT`, Nullable): Foreign reference to the originating `interview_plan_rounds(id)`.
- Existing columns leveraged: `company_id`, `application_id`, `round`, `interview_type`, `stage`, `interview_title`, `status`, `scheduled_at`, `duration_minutes`, `location`, `meeting_link`, `notes`.

### 1.2 `interview_plans` Table
```sql
CREATE TABLE IF NOT EXISTS interview_plans (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 1.3 `interview_plan_rounds` Table
```sql
CREATE TABLE IF NOT EXISTS interview_plan_rounds (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES interview_plans(id) ON DELETE CASCADE,
    round_name VARCHAR(100) NOT NULL,
    round_type VARCHAR(30) NOT NULL,
    sequence_order INTEGER NOT NULL,
    expected_duration_minutes INTEGER NOT NULL DEFAULT 60,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    objective VARCHAR(1000),
    evaluation_template_key VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 1.4 `interview_assignments` Table
```sql
CREATE TABLE IF NOT EXISTS interview_assignments (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(30) NOT NULL DEFAULT 'PANEL_MEMBER',
    status VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED',
    assigned_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    notes VARCHAR(1000),
    reassignment_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_interview_assignment UNIQUE (interview_id, interviewer_id)
);
```

---

## 2. Enumerations & Value Domains

### 2.1 `InterviewPlanStatus`
- `DRAFT`: Newly created template under active composition; cannot be instantiated for candidate applications until activated.
- `ACTIVE`: Fully approved template ready for active candidate interview loops. Requires at least one round configured.
- `ARCHIVED`: Deprecated template preserved for historical audit trails; immutable against new round additions or modifications.

### 2.2 `InterviewRoundType`
- `RECRUITER_SCREEN`: Initial screening round conducted by talent acquisition. Maps canonically to `InterviewRound.HR`.
- `TECHNICAL`: Hands-on technical coding or domain problem-solving. Maps canonically to `InterviewRound.TECHNICAL`.
- `SYSTEM_DESIGN`: High-level architectural and design evaluation. Maps canonically to `InterviewRound.TECHNICAL`.
- `CODING_ASSESSMENT`: Live pair programming or timed technical challenges. Maps canonically to `InterviewRound.TECHNICAL`.
- `HIRING_MANAGER`: Leadership, expectations, and role alignment interview. Maps canonically to `InterviewRound.MANAGERIAL`.
- `BEHAVIORAL`: Values, collaboration, and behavioral assessment. Maps canonically to `InterviewRound.HR`.
- `PANEL`: Multi-interviewer composite session. Maps canonically to `InterviewRound.TECHNICAL`.
- `FINAL`: Executive / cultural alignment final round. Maps canonically to `InterviewRound.FINAL`.
- `OTHER`: Customized evaluation format. Maps canonically to `InterviewRound.OTHER`.

### 2.3 `InterviewerAssignmentRole`
- `LEAD`: Primary interviewer accountable for synthesis and synchronization. Automatically sets primary interviewer on the core `Interview` entity.
- `PANEL_MEMBER`: Co-interviewer participating in the round.
- `TECHNICAL_EVALUATOR`: Specialist evaluating specific technical skills.
- `HIRING_MANAGER`: Business or organizational stakeholder.
- `OBSERVER`: Shadow interviewer in training without direct voting weight.
- `RECRUITER`: Talent acquisition partner managing candidate logistics.

### 2.4 `AssignmentStatus`
- `ASSIGNED`: Initial state upon interviewer selection.
- `CONFIRMED`: Interviewer acknowledged participation.
- `DECLINED`: Interviewer indicated unavailability.
- `REASSIGNED`: Interviewer replaced by another panelist with documented rationale.

---

## 3. Indexing & Optimization Strategy
1. `idx_interview_plans_company_id`: Fast tenant scoping for plan catalogs.
2. `idx_plan_rounds_order`: Composite index `(plan_id, sequence_order)` optimizing sequential stage fetching and reordering operations.
3. `idx_interview_assign_unique`: Unique constraint index `(interview_id, interviewer_id)` ensuring hardware-enforced duplicate assignment prevention.
4. `idx_interview_assign_company_id`: Guarantees zero-cross-tenant leakage in multi-tenant reporting.

