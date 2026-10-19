-- =========================================================================
-- HIRRAPP MODULE 02: CANONICAL PERSONAL PROFILE, COMPANY PROFILE AND MEMBERSHIP
-- DATA ARCHITECTURE MIGRATION (V62_1)
-- =========================================================================

-- 1. Canonical Company Profile Fields
-- Ensures the canonical organization entity possesses all brand, media, and marketing identity fields
ALTER TABLE companies ADD COLUMN IF NOT EXISTS tagline VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS logo_url VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS banner_url VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_instagram VARCHAR(255);
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_youtube VARCHAR(255);

-- 2. Scoped Company Member Work Profile Fields
-- Ensures company_members possesses all work profile, department, location, contact, and lifecycle attributes
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS department VARCHAR(100);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS department_id BIGINT;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS title VARCHAR(100);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS work_email VARCHAR(150);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS reports_to_member_id BIGINT;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS phone VARCHAR(30);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS location VARCHAR(100);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS time_zone VARCHAR(50);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS about TEXT;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS access_type VARCHAR(30) DEFAULT 'FULL';
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS permissions TEXT;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS linkedin_url VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS twitter_url VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS github_url VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS website_url VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS experience VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS skills TEXT;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_name VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_phone VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_relation VARCHAR(255);
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS last_active TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS removed_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS removed_by_user_id BIGINT;

-- Foreign key for removed_by if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_company_members_removed_by'
    ) THEN
        ALTER TABLE company_members
            ADD CONSTRAINT fk_company_members_removed_by
            FOREIGN KEY (removed_by_user_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;
END $$;

-- 3. Canonical Personal User Profile Fields
-- Ensures user_profiles possesses complete personal candidate fields and privacy flags
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS additional_name VARCHAR(50);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS pronouns VARCHAR(50);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS industry VARCHAR(100);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS current_position VARCHAR(100);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS about_summary TEXT;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS custom_url VARCHAR(100);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS public_visibility BOOLEAN DEFAULT TRUE;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS share_updates BOOLEAN DEFAULT TRUE;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS recruiter_signal BOOLEAN DEFAULT TRUE;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS website_url VARCHAR(255);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS website_type VARCHAR(50);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS instant_messaging VARCHAR(100);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS birthday_month VARCHAR(20);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS birthday_day VARCHAR(10);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS phone_type VARCHAR(20);
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS cover_photo_url TEXT;
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS address VARCHAR(255);

-- 4. Unique Constraints and Performance Indexes
CREATE UNIQUE INDEX IF NOT EXISTS idx_company_members_user_company ON company_members (user_id, company_id);
CREATE INDEX IF NOT EXISTS idx_company_members_user_status ON company_members (user_id, status);
CREATE INDEX IF NOT EXISTS idx_company_members_dept ON company_members (company_id, department);
CREATE INDEX IF NOT EXISTS idx_user_profiles_custom_url ON user_profiles (custom_url);
