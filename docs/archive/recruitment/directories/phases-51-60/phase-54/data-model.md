# Module 54: Data Model & Schema Specification

## 1. Overview
The Module 54 database schema is established via migration `V118_1__recruiter_talent_pools_candidate_rediscovery_and_saved_cohorts.sql`. It defines six relational tables with foreign keys and performance indexes for tenant-isolated candidate pipeline organization.

---

## 2. Entity-Relationship Diagram

```mermaid
erDiagram
    COMPANIES ||--o{ TALENT_POOLS : owns
    USERS ||--o{ TALENT_POOLS : creates
    TALENT_POOLS ||--o{ TALENT_POOL_MEMBERS : contains
    USERS ||--o{ TALENT_POOL_MEMBERS : candidate
    TALENT_POOL_MEMBERS ||--o{ TALENT_POOL_MEMBER_TAGS : labeled_by
    COMPANIES ||--o{ RECRUITER_CANDIDATE_NOTES : maintains
    USERS ||--o{ RECRUITER_CANDIDATE_NOTES : notes_about
    COMPANIES ||--o{ SAVED_CANDIDATE_COHORTS : owns
    TALENT_POOLS ||--o| SAVED_CANDIDATE_COHORTS : linked_to
    TALENT_POOLS ||--o{ TALENT_POOL_ACTIVITY_LOGS : records
```

---

## 3. Schema Definitions

### 3.1 `talent_pools`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique identifier |
| `company_id` | BIGINT | NOT NULL REFERENCES companies(id) | Tenant owner |
| `name` | VARCHAR(150) | NOT NULL | Human-readable pool name |
| `description` | TEXT | | Purpose and pipeline description |
| `category` | VARCHAR(50) | NOT NULL DEFAULT 'GENERAL' | Pipeline category (e.g. `ENGINEERING`, `DESIGN`, `FUTURE_PIPELINE`) |
| `sharing_scope` | VARCHAR(30) | NOT NULL DEFAULT 'TEAM' | `PRIVATE`, `TEAM`, `COMPANY_WIDE` |
| `status` | VARCHAR(30) | NOT NULL DEFAULT 'ACTIVE' | `ACTIVE`, `ARCHIVED` |
| `created_by_user_id`| BIGINT | NOT NULL REFERENCES users(id) | Pool creator |
| `created_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Timestamp |
| `updated_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Timestamp |

- **Unique Index:** `uq_talent_pools_company_name` ON `(company_id, LOWER(name)) WHERE status = 'ACTIVE'`.

### 3.2 `talent_pool_members`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique identifier |
| `pool_id` | BIGINT | NOT NULL REFERENCES talent_pools(id) | Parent talent pool |
| `candidate_user_id` | BIGINT | NOT NULL REFERENCES users(id) | Pooled candidate |
| `company_id` | BIGINT | NOT NULL REFERENCES companies(id) | Redundant tenant reference for fast indexing |
| `status` | VARCHAR(30) | NOT NULL DEFAULT 'ACTIVE' | `ACTIVE`, `REMOVED` |
| `inclusion_reason` | VARCHAR(500) | | Context regarding why the candidate was pooled |
| `source` | VARCHAR(50) | DEFAULT 'MANUAL' | `MANUAL`, `SAVED_COHORT`, `REDISCOVERY` |
| `added_by_user_id` | BIGINT | NOT NULL REFERENCES users(id) | Adding recruiter |
| `added_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Timestamp |
| `removed_at` | TIMESTAMPTZ | | Removal timestamp |
| `removed_by_user_id`| BIGINT | REFERENCES users(id) | Recruiter who removed candidate |

- **Unique Index:** `uq_talent_pool_active_member` ON `(pool_id, candidate_user_id) WHERE status = 'ACTIVE'`.

### 3.3 `talent_pool_member_tags`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique identifier |
| `pool_member_id` | BIGINT | NOT NULL REFERENCES talent_pool_members(id) | Targeted membership |
| `company_id` | BIGINT | NOT NULL REFERENCES companies(id) | Company scope |
| `tag_name` | VARCHAR(60) | NOT NULL | Normalized lowercase tag |
| `created_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Creation timestamp |

- **Unique Index:** `uq_pool_member_tag` ON `(pool_member_id, LOWER(tag_name))`.

### 3.4 `recruiter_candidate_notes`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique identifier |
| `company_id` | BIGINT | NOT NULL REFERENCES companies(id) | Tenant owner |
| `candidate_user_id` | BIGINT | NOT NULL REFERENCES users(id) | Subject candidate |
| `pool_id` | BIGINT | REFERENCES talent_pools(id) | Optional pool reference |
| `author_user_id` | BIGINT | NOT NULL REFERENCES users(id) | Authoring recruiter |
| `note_content` | TEXT | NOT NULL | Confidential recruiter notes |
| `visibility` | VARCHAR(30) | NOT NULL DEFAULT 'TEAM' | `PRIVATE` (author only) vs `TEAM` (company recruiters) |
| `created_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Timestamp |
| `updated_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Timestamp |

### 3.5 `saved_candidate_cohorts`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique identifier |
| `company_id` | BIGINT | NOT NULL REFERENCES companies(id) | Tenant owner |
| `cohort_name` | VARCHAR(150) | NOT NULL | Cohort title |
| `description` | TEXT | | Cohort strategy |
| `cohort_type` | VARCHAR(30) | NOT NULL DEFAULT 'DYNAMIC' | `DYNAMIC` vs `STATIC` |
| `search_criteria_json`| TEXT | NOT NULL DEFAULT '{}' | Serialized query criteria |
| `pool_id` | BIGINT | REFERENCES talent_pools(id) | Linked talent pool for static cohorts |
| `sharing_scope` | VARCHAR(30) | NOT NULL DEFAULT 'TEAM' | Visibility scope |
| `status` | VARCHAR(30) | NOT NULL DEFAULT 'ACTIVE' | `ACTIVE`, `ARCHIVED` |
| `created_by_user_id`| BIGINT | NOT NULL REFERENCES users(id) | Creator user |
| `created_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Creation timestamp |
| `updated_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Updated timestamp |

### 3.6 `talent_pool_activity_logs`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique identifier |
| `company_id` | BIGINT | NOT NULL REFERENCES companies(id) | Tenant owner |
| `pool_id` | BIGINT | NOT NULL REFERENCES talent_pools(id) | Target pool |
| `actor_user_id` | BIGINT | NOT NULL REFERENCES users(id) | Acting recruiter |
| `activity_type` | VARCHAR(50) | NOT NULL | `POOL_CREATED`, `CANDIDATE_ADDED`, `TAG_ADDED`, etc. |
| `details` | VARCHAR(500) | | Human-readable log details |
| `created_at` | TIMESTAMPTZ | NOT NULL DEFAULT NOW() | Log timestamp |

