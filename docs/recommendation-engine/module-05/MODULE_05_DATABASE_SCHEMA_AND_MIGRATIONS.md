# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 05: DATABASE SCHEMA & MIGRATION SPECIFICATION

### 1. Schema Definitions & Table Structure

#### Table: `user_recommendation_preferences`
```sql
CREATE TABLE IF NOT EXISTS user_recommendation_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    discovery_pace VARCHAR(20) NOT NULL DEFAULT 'BALANCED',
    include_remote_outside_country BOOLEAN NOT NULL DEFAULT FALSE,
    notify_on_high_confidence_match BOOLEAN NOT NULL DEFAULT TRUE,
    min_match_score_threshold INT NOT NULL DEFAULT 70,
    preferred_job_types VARCHAR(500),
    preferred_locations VARCHAR(500),
    excluded_categories VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_rec_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_user_rec_pref_pace CHECK (discovery_pace IN ('EXPLORATORY', 'BALANCED', 'STRICT')),
    CONSTRAINT chk_user_rec_pref_min_score CHECK (min_match_score_threshold BETWEEN 50 AND 95)
);
```

#### Table: `recommendation_history`
```sql
CREATE TABLE IF NOT EXISTS recommendation_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    match_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    algorithm_version VARCHAR(50) NOT NULL DEFAULT 'v1.0-hybrid',
    tracking_id VARCHAR(100),
    company_id BIGINT,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_history_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL
);
```

---

### 2. Indexes and Foreign Keys

| Index Name | Target Table | Target Columns | Purpose |
|---|---|---|---|
| `idx_user_rec_pref_user` | `user_recommendation_preferences` | `user_id` | Fast unique preference resolution |
| `idx_rec_hist_user_created` | `recommendation_history` | `user_id, created_at DESC` | Reverse-chronological history paging |
| `idx_rec_hist_user_cat` | `recommendation_history` | `user_id, category, created_at DESC` | Category-filtered history lookups |
| `idx_rec_hist_tracking` | `recommendation_history` | `tracking_id` | Delivery batch correlation |
| `idx_rec_hist_expires_at`| `recommendation_history` | `expires_at` | Retention cleanup purge query acceleration |

---

### 3. Migrations Applied
* Forward manual migration: `src/main/resources/db/manual/V47_1__recommendation_preferences_and_history.sql`
* Baseline schema sync: Appended DDL statements with `^^^` batch delimiter to `src/main/resources/schema.sql`.
