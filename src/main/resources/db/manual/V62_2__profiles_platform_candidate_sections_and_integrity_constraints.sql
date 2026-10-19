-- =========================================================================
-- HIRRAPP MODULE 04: PROFILES PLATFORM CANDIDATE SECTIONS, PREFERENCES AND
-- DATA INTEGRITY CONSTRAINTS MIGRATION (V62_2)
-- =========================================================================

-- 1. Missing Parity Columns on USERS Table
ALTER TABLE users ADD COLUMN IF NOT EXISTS phone VARCHAR(30);
ALTER TABLE users ADD COLUMN IF NOT EXISTS bio VARCHAR(1000);
ALTER TABLE users ADD COLUMN IF NOT EXISTS title VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS department VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS work_location VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS timezone VARCHAR(50);
ALTER TABLE users ADD COLUMN IF NOT EXISTS employee_id VARCHAR(50);
ALTER TABLE users ADD COLUMN IF NOT EXISTS two_factor_enabled BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS status VARCHAR(30);
ALTER TABLE users ADD COLUMN IF NOT EXISTS company_name VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS assigned_manager VARCHAR(100);
ALTER TABLE users ADD COLUMN IF NOT EXISTS account_expiry_date DATE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS notes VARCHAR(1000);
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE;

-- 2. Missing Parity Columns on COMPANIES Table
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE;
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE;

-- 3. Candidate Career History & Portfolio Section Tables (13 Tables)

-- 3.1 User Experiences Table
CREATE TABLE IF NOT EXISTS user_experiences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    employment_type VARCHAR(50),
    company_name VARCHAR(150) NOT NULL,
    location VARCHAR(100),
    location_type VARCHAR(50),
    currently_working BOOLEAN DEFAULT FALSE,
    start_month VARCHAR(20),
    start_year INTEGER,
    end_month VARCHAR(20),
    end_year INTEGER,
    description TEXT,
    skills TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_experiences_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_experiences_user_id ON user_experiences (user_id);
CREATE INDEX IF NOT EXISTS idx_user_experiences_company ON user_experiences (company_name);

-- 3.2 User Educations Table
CREATE TABLE IF NOT EXISTS user_educations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    school VARCHAR(150) NOT NULL,
    degree VARCHAR(100),
    field_of_study VARCHAR(100),
    start_year INTEGER,
    end_year INTEGER,
    grade VARCHAR(50),
    activities TEXT,
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_educations_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_educations_user_id ON user_educations (user_id);

-- 3.3 User Certifications Table
CREATE TABLE IF NOT EXISTS user_certifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    issuing_organization VARCHAR(150) NOT NULL,
    issue_month VARCHAR(20),
    issue_year INTEGER,
    expiration_month VARCHAR(20),
    expiration_year INTEGER,
    credential_id VARCHAR(100),
    credential_url VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_certifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_certifications_user_id ON user_certifications (user_id);

-- 3.4 User Projects Table
CREATE TABLE IF NOT EXISTS user_projects (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    currently_working BOOLEAN DEFAULT FALSE,
    start_month VARCHAR(20),
    start_year INTEGER,
    end_month VARCHAR(20),
    end_year INTEGER,
    associated_with VARCHAR(150),
    project_url VARCHAR(255),
    description TEXT,
    skills TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_projects_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_projects_user_id ON user_projects (user_id);

-- 3.5 User Volunteers Table
CREATE TABLE IF NOT EXISTS user_volunteers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    organization VARCHAR(150) NOT NULL,
    role VARCHAR(150) NOT NULL,
    cause VARCHAR(100),
    currently_volunteering BOOLEAN DEFAULT FALSE,
    start_month VARCHAR(20),
    start_year INTEGER,
    end_month VARCHAR(20),
    end_year INTEGER,
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_volunteers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_volunteers_user_id ON user_volunteers (user_id);

-- 3.6 User Honors Table
CREATE TABLE IF NOT EXISTS user_honors (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    issuer VARCHAR(150) NOT NULL,
    issue_date VARCHAR(50),
    associated_with VARCHAR(150),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_honors_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_honors_user_id ON user_honors (user_id);

-- 3.7 User Publications Table
CREATE TABLE IF NOT EXISTS user_publications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    publisher VARCHAR(150) NOT NULL,
    publication_date VARCHAR(50),
    authors VARCHAR(255),
    publication_url VARCHAR(255),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_publications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_publications_user_id ON user_publications (user_id);

-- 3.8 User Patents Table
CREATE TABLE IF NOT EXISTS user_patents (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    patent_office VARCHAR(150),
    patent_number VARCHAR(100),
    issue_date VARCHAR(50),
    patent_url VARCHAR(255),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_patents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_patents_user_id ON user_patents (user_id);

-- 3.9 User Test Scores Table
CREATE TABLE IF NOT EXISTS user_test_scores (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    score VARCHAR(50) NOT NULL,
    test_date VARCHAR(50),
    associated_with VARCHAR(150),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_test_scores_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_test_scores_user_id ON user_test_scores (user_id);

-- 3.10 User Courses Table
CREATE TABLE IF NOT EXISTS user_courses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_name VARCHAR(150) NOT NULL,
    course_number VARCHAR(100),
    associated_with VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_courses_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_courses_user_id ON user_courses (user_id);

-- 3.11 User Organizations Table
CREATE TABLE IF NOT EXISTS user_organizations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    organization_name VARCHAR(150) NOT NULL,
    position_held VARCHAR(100),
    currently_member BOOLEAN DEFAULT FALSE,
    start_date VARCHAR(50),
    end_date VARCHAR(50),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_organizations_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_organizations_user_id ON user_organizations (user_id);

-- 3.12 User Causes Table
CREATE TABLE IF NOT EXISTS user_causes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    cause_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_causes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_causes_user_id ON user_causes (user_id);

-- 3.13 User Career Breaks Table
CREATE TABLE IF NOT EXISTS user_career_breaks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    break_type VARCHAR(100) NOT NULL,
    location VARCHAR(100),
    start_date VARCHAR(50),
    end_date VARCHAR(50),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_career_breaks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_career_breaks_user_id ON user_career_breaks (user_id);

-- 4. Candidate Preferences, Onboarding & Alerts Tables

-- 4.1 User Job Preferences Table
CREATE TABLE IF NOT EXISTS user_job_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    job_category VARCHAR(100) NOT NULL,
    salary_min NUMERIC(15, 2),
    salary_max NUMERIC(15, 2),
    salary_currency VARCHAR(10),
    prefer_not_to_specify_salary BOOLEAN NOT NULL DEFAULT FALSE,
    notice_period VARCHAR(50),
    expected_salary VARCHAR(50),
    start_date VARCHAR(50),
    visibility VARCHAR(50) DEFAULT 'everyone',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_job_preferences_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_job_preferences_user_id ON user_job_preferences (user_id);

-- Element Collections for User Job Preferences
CREATE TABLE IF NOT EXISTS user_preferred_job_titles (
    job_preference_id BIGINT NOT NULL,
    job_title VARCHAR(100) NOT NULL,
    CONSTRAINT fk_pref_titles_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_pref_titles_pref_id ON user_preferred_job_titles (job_preference_id);

CREATE TABLE IF NOT EXISTS user_preferred_work_modes (
    job_preference_id BIGINT NOT NULL,
    work_mode VARCHAR(50) NOT NULL,
    CONSTRAINT fk_pref_modes_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_pref_modes_pref_id ON user_preferred_work_modes (job_preference_id);

CREATE TABLE IF NOT EXISTS user_preferred_locations (
    job_preference_id BIGINT NOT NULL,
    location VARCHAR(100) NOT NULL,
    CONSTRAINT fk_pref_locs_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_pref_locs_pref_id ON user_preferred_locations (job_preference_id);

CREATE TABLE IF NOT EXISTS user_preferred_employment_types (
    job_preference_id BIGINT NOT NULL,
    employment_type VARCHAR(50) NOT NULL,
    CONSTRAINT fk_pref_emp_types_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_pref_emp_types_pref_id ON user_preferred_employment_types (job_preference_id);

-- 4.2 User Career Goals Table
CREATE TABLE IF NOT EXISTS user_career_goals (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    goal VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_career_goals_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_career_goals_user_goal UNIQUE (user_id, goal)
);
CREATE INDEX IF NOT EXISTS idx_user_career_goals_user_id ON user_career_goals (user_id);

-- 4.3 User Onboarding Progress Table
CREATE TABLE IF NOT EXISTS user_onboarding_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    current_step INTEGER NOT NULL DEFAULT 1,
    completed_steps VARCHAR(255) NOT NULL DEFAULT '',
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_onboarding_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_user_onboarding_user_id ON user_onboarding_progress (user_id);

-- 4.4 Job Alerts Table
CREATE TABLE IF NOT EXISTS job_alerts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    location VARCHAR(200),
    frequency VARCHAR(50) NOT NULL DEFAULT 'daily',
    notification_type VARCHAR(50) NOT NULL DEFAULT 'email_and_notification',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_alerts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_job_alerts_user_id ON job_alerts (user_id);
