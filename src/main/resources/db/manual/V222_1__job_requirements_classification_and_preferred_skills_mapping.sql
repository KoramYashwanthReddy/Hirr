-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V222.1
-- DOMAIN: JOB_REQUIREMENTS_CLASSIFICATION (Module 22)
-- DESCRIPTION: Job Requirement Classification & Required-versus-Preferred Mapping
-- AUTHOR: HirrApp Enterprise Engineering Team
-- ============================================================================

-- 1. Ensure required_skills, preferred_skills, required_qualifications, preferred_qualifications columns exist
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_skills VARCHAR(2000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_skills VARCHAR(2000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_qualifications VARCHAR(3000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_qualifications VARCHAR(3000);

-- 2. Extend job_postings with preferred experience years bounds if desirable
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_experience_years INT;

-- 3. Data safety & normalization: populate required_skills from generic skills when required_skills is empty
UPDATE job_postings
SET required_skills = skills
WHERE (required_skills IS NULL OR required_skills = '')
  AND (skills IS NOT NULL AND skills != '');

-- 4. Create performance indexes for requirement searches and filtering
CREATE INDEX IF NOT EXISTS idx_job_postings_skills_pref
    ON job_postings(id)
    WHERE required_skills IS NOT NULL OR preferred_skills IS NOT NULL;

