# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 04: DATABASE SCHEMA & MIGRATION SPECIFICATION

### 1. Database Architecture & Conventions
* **Target Engine**: PostgreSQL 16+
* **ORM**: Hibernate 6.x / Spring Data JPA
* **DDL Strategy**: Spring SQL Initialization (`schema.sql` with `^^^` delimiter) and Flyway-compatible versioned manual scripts in `db/manual/`.
* **Primary Key Generation**: `IDENTITY` (`BIGINT GENERATED ALWAYS AS IDENTITY`).
* **Timestamp Standards**: `TIMESTAMP WITH TIME ZONE` defaulting to `CURRENT_TIMESTAMP`.

---

### 2. Table Definition: `recommendation_configs`

```sql
CREATE TABLE IF NOT EXISTS recommendation_configs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    company_id BIGINT UNIQUE,
    engine_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    jobs_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    similar_jobs_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    companies_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    people_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    candidates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    skills_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    career_growth_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    hiring_actions_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_prep_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    default_page_size INTEGER NOT NULL DEFAULT 20,
    max_page_size INTEGER NOT NULL DEFAULT 50,
    min_match_score INTEGER NOT NULL DEFAULT 35,
    cache_ttl_minutes INTEGER NOT NULL DEFAULT 30,
    refresh_interval_hours INTEGER NOT NULL DEFAULT 24,
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT chk_rec_cfg_default_page_size CHECK (default_page_size BETWEEN 1 AND 50),
    CONSTRAINT chk_rec_cfg_max_page_size CHECK (max_page_size BETWEEN 1 AND 100),
    CONSTRAINT chk_rec_cfg_min_match_score CHECK (min_match_score BETWEEN 0 AND 100),
    CONSTRAINT chk_rec_cfg_cache_ttl CHECK (cache_ttl_minutes BETWEEN 1 AND 1440),
    CONSTRAINT chk_rec_cfg_refresh_interval CHECK (refresh_interval_hours BETWEEN 1 AND 168)
);
```

---

### 3. Indexes & Constraints

| Index / Constraint Name | Target Columns | Purpose |
|---|---|---|
| `recommendation_configs_pkey` | `id` | Primary key |
| `recommendation_configs_company_id_key` | `company_id` | Enforces single configuration row per tenant organization |
| `idx_rec_configs_company_id` | `company_id` | Accelerates tenant configuration lookup |
| `chk_rec_cfg_default_page_size` | `default_page_size` | Enforces bound `[1, 50]` at database layer |
| `chk_rec_cfg_max_page_size` | `max_page_size` | Enforces bound `[1, 100]` at database layer |
| `chk_rec_cfg_min_match_score` | `min_match_score` | Enforces percentage range `[0, 100]` |
| `chk_rec_cfg_cache_ttl` | `cache_ttl_minutes` | Enforces TTL range `[1, 1440]` |
| `chk_rec_cfg_refresh_interval` | `refresh_interval_hours` | Enforces recalculation interval `[1, 168]` |

---

### 4. Migration Files Added
1. **Manual Patch**:
   `src/main/resources/db/manual/V46_1__recommendation_configuration_and_flags.sql`
2. **Schema Baseline Integration**:
   Appended table DDL and index creation statements with `^^^` batch delimiter to `src/main/resources/schema.sql`.
