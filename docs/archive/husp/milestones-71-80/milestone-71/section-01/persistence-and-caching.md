# Hirr Unified Search Platform (HUSP) — Module 71
## Persistence and Caching Strategy

### 1. PostgreSQL Schema Design

Personalization preferences are persisted in PostgreSQL table `user_search_preferences`:

```sql
CREATE TABLE IF NOT EXISTS user_search_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    personalization_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    
    -- Category A: Location
    preferred_locations TEXT[] DEFAULT '{}',
    remote_only BOOLEAN NOT NULL DEFAULT FALSE,
    location_boost_weight DOUBLE PRECISION NOT NULL DEFAULT 0.25,
    
    -- Category B: Employment
    preferred_employment_types TEXT[] DEFAULT '{}',
    employment_boost_weight DOUBLE PRECISION NOT NULL DEFAULT 0.20,
    
    -- Category C: Experience
    min_experience_years INTEGER NOT NULL DEFAULT 0,
    max_experience_years INTEGER NOT NULL DEFAULT 30,
    experience_boost_weight DOUBLE PRECISION NOT NULL DEFAULT 0.20,
    
    -- Category D: Skills
    preferred_skills TEXT[] DEFAULT '{}',
    required_skills TEXT[] DEFAULT '{}',
    skill_boost_weight DOUBLE PRECISION NOT NULL DEFAULT 0.35,
    
    -- Category E: Industry & Department
    preferred_industries TEXT[] DEFAULT '{}',
    preferred_departments TEXT[] DEFAULT '{}',
    industry_boost_weight DOUBLE PRECISION NOT NULL DEFAULT 0.15,
    
    -- Category F: Presentation Defaults
    default_sort VARCHAR(50) NOT NULL DEFAULT 'relevance',
    default_page_size INTEGER NOT NULL DEFAULT 20,
    default_domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    filter_sidebar_default_open BOOLEAN NOT NULL DEFAULT TRUE,
    compact_card_view BOOLEAN NOT NULL DEFAULT FALSE,
    
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_search_prefs_user_id ON user_search_preferences (user_id);
```

### 2. Redis Caching Architecture

1. **Key Pattern**: `husp:search:prefs:user:{userId}`
2. **TTL**: 3600 seconds (1 hour).
3. **Invalidation Policy**:
   - Write-through invalidation: Any `PUT`, `PATCH`, `DELETE`, or `POST /toggle` triggers immediate eviction of the user-scoped Redis key.
4. **Resilience & Fault Tolerance**:
   - The caching service (`SearchPreferencesCacheService`) wraps Redis operations in defensive try-catch handlers.
   - If Redis is unavailable or times out, the system automatically falls back to direct database retrieval with zero interruption to search execution.

