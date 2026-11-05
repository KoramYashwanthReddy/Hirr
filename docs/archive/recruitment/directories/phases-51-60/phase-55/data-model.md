# Module 55 — Collaborative Hiring Calibration Data Model

## 1. Relational Schema Architecture

Module 55 persists calibration collaboration states, discussion threads, action items, and immutable consensus snapshots across 5 tables in PostgreSQL:

1. `hiring_calibration_workspaces`
2. `calibration_discussion_topics`
3. `calibration_discussion_comments`
4. `calibration_action_items`
5. `calibration_consensus_history`

All tables include:
- `company_id` foreign key for strict tenant isolation.
- Automatic creation and update timestamps (`created_at`, `updated_at`).
- B-tree and multi-column indexes optimizing candidate/job lookups and status filtering.

---

## 2. Table Specifications

### 2.1 `hiring_calibration_workspaces`
Central entity maintaining calibration status and aggregated consensus for a candidate application.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique workspace identifier |
| `company_id` | BIGINT | NOT NULL | Tenant identifier |
| `application_id` | BIGINT | NOT NULL | Reference to `job_applications.id` |
| `job_id` | BIGINT | NOT NULL | Requisition reference |
| `consensus_status` | VARCHAR(40) | NOT NULL DEFAULT 'PENDING_REVIEWS' | Workflow status |
| `consensus_outcome` | VARCHAR(40) | NULL | Formal consensus classification |
| `consensus_rationale` | TEXT | NULL | Panel summary justification |
| `key_strengths` | TEXT | NULL | Consensus strengths identified |
| `primary_concerns` | TEXT | NULL | Consensus risks/concerns noted |
| `conditions` | TEXT | NULL | Hiring conditions / leveling notes |
| `consensus_recorded_by_user_id` | BIGINT | NULL | User who committed consensus |
| `consensus_recorded_at` | TIMESTAMP | NULL | Consensus timestamp |
| `decision_readiness_status` | VARCHAR(30) | NOT NULL DEFAULT 'NOT_READY' | Readiness state |
| `decision_blockers_json` | TEXT | NULL | JSON array of active blockers |
| `version` | BIGINT | NOT NULL DEFAULT 1 | Optimistic locking version |
| `created_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Created time |
| `updated_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Last modified time |

**Constraints & Indexes:**
- `uq_hiring_calibration_company_app`: UNIQUE (`company_id`, `application_id`)
- `idx_calib_ws_comp_status`: (`company_id`, `consensus_status`)
- `idx_calib_ws_app`: (`application_id`)

---

### 2.2 `calibration_discussion_topics`
Discussion categories created by hiring panel members to focus deliberations on specific disparities or concerns.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique topic ID |
| `workspace_id` | BIGINT | NOT NULL | Parent workspace reference |
| `company_id` | BIGINT | NOT NULL | Tenant identifier |
| `topic_type` | VARCHAR(40) | NOT NULL | `CRITERION_DISPARITY`, `SCORECARD_CLARIFICATION`, `EXPERIENCE_DISCREPANCY`, `RED_FLAG_REVIEW`, `GENERAL_CONSENSUS` |
| `criterion_name` | VARCHAR(100) | NULL | Targeted evaluation criterion |
| `title` | VARCHAR(255) | NOT NULL | Topic title |
| `description` | TEXT | NULL | Contextual description |
| `status` | VARCHAR(30) | NOT NULL DEFAULT 'OPEN' | `OPEN`, `RESOLVED` |
| `created_by_user_id` | BIGINT | NOT NULL | Author |
| `resolved_by_user_id` | BIGINT | NULL | Resolving user |
| `resolution_summary` | TEXT | NULL | Final alignment rationale |
| `resolved_at` | TIMESTAMP | NULL | Resolution timestamp |

---

### 2.3 `calibration_discussion_comments`
Comments and arguments provided by panel members within a topic.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique comment ID |
| `topic_id` | BIGINT | NOT NULL | Parent topic reference |
| `workspace_id` | BIGINT | NOT NULL | Workspace reference |
| `company_id` | BIGINT | NOT NULL | Tenant identifier |
| `author_user_id` | BIGINT | NOT NULL | Commenter user ID |
| `content` | TEXT | NOT NULL | Comment text |
| `agreement` | VARCHAR(30) | NOT NULL DEFAULT 'NEUTRAL' | `AGREE`, `DISAGREE`, `NEUTRAL`, `SEEKING_CLARIFICATION` |
| `created_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Created time |

---

### 2.4 `calibration_action_items`
Structured tasks required prior to reaching final hiring consensus.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique action item ID |
| `workspace_id` | BIGINT | NOT NULL | Parent workspace reference |
| `company_id` | BIGINT | NOT NULL | Tenant identifier |
| `description` | TEXT | NOT NULL | Task description |
| `assigned_to_user_id` | BIGINT | NULL | Assignee |
| `due_date` | DATE | NULL | Target completion date |
| `status` | VARCHAR(30) | NOT NULL DEFAULT 'PENDING' | `PENDING`, `RESOLVED`, `CANCELLED` |
| `created_by_user_id` | BIGINT | NOT NULL | Creator |
| `resolved_by_user_id` | BIGINT | NULL | Resolver |
| `resolution_notes` | TEXT | NULL | Outcome notes |
| `resolved_at` | TIMESTAMP | NULL | Resolution timestamp |

---

### 2.5 `calibration_consensus_history`
Append-only immutable audit trail capturing every iteration of team consensus.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | History record ID |
| `workspace_id` | BIGINT | NOT NULL | Parent workspace reference |
| `company_id` | BIGINT | NOT NULL | Tenant identifier |
| `revision_number` | INT | NOT NULL | Monotonically increasing revision counter |
| `consensus_status` | VARCHAR(40) | NOT NULL | Status at snapshot |
| `consensus_outcome` | VARCHAR(40) | NOT NULL | Outcome at snapshot |
| `summary_rationale` | TEXT | NOT NULL | Rationale at snapshot |
| `key_strengths` | TEXT | NULL | Strengths at snapshot |
| `primary_concerns` | TEXT | NULL | Concerns at snapshot |
| `conditions` | TEXT | NULL | Leveling/conditions at snapshot |
| `decision_readiness_snapshot` | VARCHAR(30) | NOT NULL | Readiness at snapshot |
| `recorded_by_user_id` | BIGINT | NOT NULL | User who recorded this revision |
| `recorded_at` | TIMESTAMP | NOT NULL DEFAULT CURRENT_TIMESTAMP | Immutable timestamp |

**Indexes:**
- `idx_calib_hist_ws_rev`: (`workspace_id`, `revision_number`)
- `idx_calib_hist_comp`: (`company_id`)
