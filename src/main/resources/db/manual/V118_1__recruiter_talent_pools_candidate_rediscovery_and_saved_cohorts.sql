-- V118_1: Recruiter Talent Pools, Candidate Rediscovery & Saved Cohorts (Module 54)

-- 1. Talent Pools
CREATE TABLE IF NOT EXISTS talent_pools (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    sharing_scope VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_talent_pools_company_name 
    ON talent_pools (company_id, LOWER(name)) 
    WHERE status = 'ACTIVE';

CREATE INDEX IF NOT EXISTS idx_talent_pools_company_status 
    ON talent_pools (company_id, status);

-- 2. Talent Pool Members
CREATE TABLE IF NOT EXISTS talent_pool_members (
    id BIGSERIAL PRIMARY KEY,
    pool_id BIGINT NOT NULL REFERENCES talent_pools(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    inclusion_reason VARCHAR(500),
    source VARCHAR(50) DEFAULT 'MANUAL',
    added_by_user_id BIGINT NOT NULL REFERENCES users(id),
    added_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    removed_at TIMESTAMP WITH TIME ZONE,
    removed_by_user_id BIGINT REFERENCES users(id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_talent_pool_active_member 
    ON talent_pool_members (pool_id, candidate_user_id) 
    WHERE status = 'ACTIVE';

CREATE INDEX IF NOT EXISTS idx_talent_pool_members_pool_status 
    ON talent_pool_members (pool_id, status);

CREATE INDEX IF NOT EXISTS idx_talent_pool_members_candidate 
    ON talent_pool_members (candidate_user_id);

CREATE INDEX IF NOT EXISTS idx_talent_pool_members_company 
    ON talent_pool_members (company_id);

-- 3. Talent Pool Member Tags
CREATE TABLE IF NOT EXISTS talent_pool_member_tags (
    id BIGSERIAL PRIMARY KEY,
    pool_member_id BIGINT NOT NULL REFERENCES talent_pool_members(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    tag_name VARCHAR(60) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_pool_member_tag 
    ON talent_pool_member_tags (pool_member_id, LOWER(tag_name));

CREATE INDEX IF NOT EXISTS idx_pool_member_tags_member 
    ON talent_pool_member_tags (pool_member_id);

CREATE INDEX IF NOT EXISTS idx_pool_member_tags_company_tag 
    ON talent_pool_member_tags (company_id, tag_name);

-- 4. Recruiter Candidate Notes
CREATE TABLE IF NOT EXISTS recruiter_candidate_notes (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    pool_id BIGINT REFERENCES talent_pools(id) ON DELETE SET NULL,
    author_user_id BIGINT NOT NULL REFERENCES users(id),
    note_content TEXT NOT NULL,
    visibility VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_recruiter_notes_candidate_company 
    ON recruiter_candidate_notes (candidate_user_id, company_id);

CREATE INDEX IF NOT EXISTS idx_recruiter_notes_pool 
    ON recruiter_candidate_notes (pool_id);

-- 5. Saved Candidate Cohorts
CREATE TABLE IF NOT EXISTS saved_candidate_cohorts (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    cohort_name VARCHAR(150) NOT NULL,
    description TEXT,
    cohort_type VARCHAR(30) NOT NULL DEFAULT 'DYNAMIC',
    search_criteria_json TEXT NOT NULL DEFAULT '{}',
    pool_id BIGINT REFERENCES talent_pools(id) ON DELETE SET NULL,
    sharing_scope VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_saved_cohorts_company_status 
    ON saved_candidate_cohorts (company_id, status);

-- 6. Talent Pool Activity Logs
CREATE TABLE IF NOT EXISTS talent_pool_activity_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    pool_id BIGINT NOT NULL REFERENCES talent_pools(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id),
    activity_type VARCHAR(50) NOT NULL,
    details VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_talent_pool_logs_pool 
    ON talent_pool_activity_logs (pool_id, created_at DESC);

