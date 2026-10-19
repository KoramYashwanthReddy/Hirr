-- ====================================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 09: USER PROFILE, SKILLS & CAREER INTELLIGENCE
-- Migration V50_1: Backward-compatible enhancements to user_skills table
-- ====================================================================================

-- 1. Add proficiency_level column if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'user_skills' AND column_name = 'proficiency_level'
    ) THEN
        ALTER TABLE user_skills ADD COLUMN proficiency_level VARCHAR(30) DEFAULT 'INTERMEDIATE';
    END IF;
END $$;

-- 2. Add years_of_experience column if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'user_skills' AND column_name = 'years_of_experience'
    ) THEN
        ALTER TABLE user_skills ADD COLUMN years_of_experience NUMERIC(4, 1) DEFAULT 1.0;
    END IF;
END $$;

-- 3. Add verified_status column if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'user_skills' AND column_name = 'verified_status'
    ) THEN
        ALTER TABLE user_skills ADD COLUMN verified_status VARCHAR(30) DEFAULT 'DECLARED';
    END IF;
END $$;

-- 4. Create performance indexes
CREATE INDEX IF NOT EXISTS idx_user_skills_user_verified ON user_skills (user_id, verified_status);
CREATE INDEX IF NOT EXISTS idx_user_skills_proficiency ON user_skills (proficiency_level);
