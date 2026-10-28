-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V82.1
-- DOMAIN: JOB_MANAGEMENT
-- DESCRIPTION: Module 19 - Structured Job Content, Compensation, Screening Questions & Requirements
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

-- 1. Extend job_postings with structured compensation & transparency columns
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS salary_min NUMERIC(15, 2);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS salary_max NUMERIC(15, 2);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR';
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS pay_period VARCHAR(30) DEFAULT 'ANNUAL';
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS compensation_type VARCHAR(30) DEFAULT 'RANGE';
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_salary_negotiable BOOLEAN DEFAULT FALSE;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_salary_disclosed BOOLEAN DEFAULT TRUE;

-- 2. Extend job_postings with structured requirements, qualifications, and skills
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_skills VARCHAR(2000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_skills VARCHAR(2000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_qualifications VARCHAR(3000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_qualifications VARCHAR(3000);

-- 3. Extend job_postings with experience, education, certifications, and work mode
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS min_experience_years INT;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS max_experience_years INT;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS education_requirement VARCHAR(150);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS certifications_requirement VARCHAR(500);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS work_mode VARCHAR(50) DEFAULT 'On-site';
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS has_screening_questions BOOLEAN DEFAULT FALSE;

-- 4. Backward-compatible data normalization for legacy records
UPDATE job_postings 
SET work_mode = CASE 
    WHEN LOWER(COALESCE(employment_type, '')) LIKE '%remote%' OR LOWER(COALESCE(location, '')) LIKE '%remote%' THEN 'Remote'
    ELSE 'On-site'
END
WHERE work_mode IS NULL OR work_mode = '';

UPDATE job_postings 
SET is_salary_disclosed = TRUE 
WHERE is_salary_disclosed IS NULL;

UPDATE job_postings 
SET currency = 'INR' 
WHERE currency IS NULL OR currency = '';

UPDATE job_postings 
SET pay_period = 'ANNUAL' 
WHERE pay_period IS NULL OR pay_period = '';

UPDATE job_postings 
SET compensation_type = 'RANGE' 
WHERE compensation_type IS NULL OR compensation_type = '';

UPDATE job_postings 
SET has_screening_questions = (dynamic_form_id IS NOT NULL)
WHERE has_screening_questions IS NULL;

-- 5. Performance and Search Indexes
CREATE INDEX IF NOT EXISTS idx_job_postings_salary_structured 
    ON job_postings(salary_min, salary_max) 
    WHERE is_salary_disclosed = TRUE;

CREATE INDEX IF NOT EXISTS idx_job_postings_experience 
    ON job_postings(min_experience_years, max_experience_years);

CREATE INDEX IF NOT EXISTS idx_job_postings_work_mode 
    ON job_postings(work_mode);

CREATE INDEX IF NOT EXISTS idx_job_postings_screening_flag 
    ON job_postings(has_screening_questions);
