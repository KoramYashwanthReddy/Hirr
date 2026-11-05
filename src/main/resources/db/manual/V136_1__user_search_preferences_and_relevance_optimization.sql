-- =============================================================================
-- HirrApp Unified Search Platform (HUSP) — Module 71
-- Personalized Search Preferences and Relevance Optimization
-- Migration: V136_1__user_search_preferences_and_relevance_optimization.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS user_search_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT,
    personalization_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    
    -- Category A: Location Preferences
    preferred_locations TEXT, -- JSON array of strings e.g. ["Bengaluru", "Remote", "Hyderabad"]
    remote_only BOOLEAN DEFAULT FALSE,
    location_boost_weight DOUBLE PRECISION DEFAULT 0.25,
    
    -- Category B: Employment Preferences
    preferred_employment_types TEXT, -- JSON array e.g. ["FULL_TIME", "CONTRACT"]
    employment_boost_weight DOUBLE PRECISION DEFAULT 0.20,
    
    -- Category C: Experience Preferences
    min_experience_years DOUBLE PRECISION DEFAULT 0.0,
    max_experience_years DOUBLE PRECISION DEFAULT 30.0,
    experience_boost_weight DOUBLE PRECISION DEFAULT 0.20,
    
    -- Category D: Skill Preferences
    preferred_skills TEXT, -- JSON array e.g. ["Java", "Spring Boot", "Docker", "PostgreSQL"]
    required_skills TEXT,  -- JSON array of user-designated must-haves
    skill_boost_weight DOUBLE PRECISION DEFAULT 0.35,
    
    -- Category E: Industry and Department Preferences
    preferred_industries TEXT,   -- JSON array e.g. ["Software & IT", "Financial Services"]
    preferred_departments TEXT,  -- JSON array e.g. ["Engineering", "Cloud Infrastructure"]
    industry_boost_weight DOUBLE PRECISION DEFAULT 0.15,
    
    -- Category F: Search Presentation Preferences
    default_sort VARCHAR(50) DEFAULT 'relevance',
    default_page_size INT DEFAULT 20,
    default_domain VARCHAR(50) DEFAULT 'JOB',
    filter_sidebar_default_open BOOLEAN DEFAULT TRUE,
    compact_card_view BOOLEAN DEFAULT FALSE,
    
    -- Audit & Optimistic Locking
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0,
    
    CONSTRAINT uq_user_search_preferences_user UNIQUE (user_id),
    CONSTRAINT chk_exp_range CHECK (min_experience_years <= max_experience_years)
);

CREATE INDEX IF NOT EXISTS idx_user_search_prefs_user_id ON user_search_preferences(user_id);
CREATE INDEX IF NOT EXISTS idx_user_search_prefs_tenant_id ON user_search_preferences(tenant_id);
CREATE INDEX IF NOT EXISTS idx_user_search_prefs_enabled ON user_search_preferences(personalization_enabled);

