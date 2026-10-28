-- ==============================================================================
-- V83_1: Module 20 — Job Categories, Skills Taxonomy, Location & Employment Classification
-- Architecture: Hierarchical Job Categories, Standardized Skills & Aliases,
--               Reference Location Catalog, Employment & Workplace Classifications.
-- Governance: Monotonically ordered, forward-only DDL with idempotent seed data.
-- ==============================================================================

-- 1. Hierarchical Job Categories Table
CREATE TABLE IF NOT EXISTS job_categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    parent_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_categories_slug UNIQUE (slug),
    CONSTRAINT fk_job_categories_parent FOREIGN KEY (parent_id) REFERENCES job_categories(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_job_categories_parent_id ON job_categories(parent_id);
CREATE INDEX IF NOT EXISTS idx_job_categories_slug ON job_categories(slug);
CREATE INDEX IF NOT EXISTS idx_job_categories_active_order ON job_categories(is_active, display_order);

-- 2. Extend Skills Table with Taxonomy References
ALTER TABLE skills ADD COLUMN IF NOT EXISTS search_key VARCHAR(150);
ALTER TABLE skills ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE skills ADD COLUMN IF NOT EXISTS description VARCHAR(500);
ALTER TABLE skills ADD COLUMN IF NOT EXISTS category_id BIGINT;

CREATE INDEX IF NOT EXISTS idx_skills_search_key ON skills(search_key);
CREATE INDEX IF NOT EXISTS idx_skills_is_active ON skills(is_active);
CREATE INDEX IF NOT EXISTS idx_skills_category_id ON skills(category_id);

-- Backfill search_key on existing skills
UPDATE skills 
SET search_key = LOWER(REGEXP_REPLACE(TRIM(name), '\s+', ' ', 'g')) 
WHERE search_key IS NULL;

-- 3. Skill Aliases Table
CREATE TABLE IF NOT EXISTS skill_aliases (
    id BIGSERIAL PRIMARY KEY,
    skill_id BIGINT NOT NULL,
    alias VARCHAR(100) NOT NULL,
    normalized_alias VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_skill_aliases_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uk_skill_aliases_normalized UNIQUE (normalized_alias)
);

CREATE INDEX IF NOT EXISTS idx_skill_aliases_skill_id ON skill_aliases(skill_id);
CREATE INDEX IF NOT EXISTS idx_skill_aliases_norm ON skill_aliases(normalized_alias);

-- 4. Reference Locations Table
CREATE TABLE IF NOT EXISTS location_references (
    id BIGSERIAL PRIMARY KEY,
    type VARCHAR(30) NOT NULL, -- COUNTRY, STATE, CITY, GLOBAL
    code VARCHAR(50),
    name VARCHAR(150) NOT NULL,
    normalized_name VARCHAR(150) NOT NULL,
    country_code VARCHAR(10),
    parent_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_location_parent FOREIGN KEY (parent_id) REFERENCES location_references(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_location_references_norm ON location_references(normalized_name);
CREATE INDEX IF NOT EXISTS idx_location_references_parent ON location_references(parent_id);
CREATE INDEX IF NOT EXISTS idx_location_references_country ON location_references(country_code);
CREATE INDEX IF NOT EXISTS idx_location_references_active_type ON location_references(is_active, type);

-- 5. Extend job_postings with Category & Location References
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS category_id BIGINT;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS location_id BIGINT;

CREATE INDEX IF NOT EXISTS idx_job_postings_category_id ON job_postings(category_id);
CREATE INDEX IF NOT EXISTS idx_job_postings_location_id ON job_postings(location_id);

-- 6. Idempotent Seed Data: Top-level and Child Categories
INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
VALUES 
    ('Technology & IT', 'technology', 'Software engineering, cloud infrastructure, AI, and IT operations', NULL, TRUE, 1),
    ('Product & Design', 'product-design', 'Product management, user experience design, and research', NULL, TRUE, 2),
    ('Sales & Marketing', 'sales-marketing', 'Enterprise sales, growth marketing, branding, and customer acquisition', NULL, TRUE, 3),
    ('Operations & Finance', 'operations-finance', 'Corporate finance, human resources, accounting, and legal operations', NULL, TRUE, 4),
    ('Healthcare & Life Sciences', 'healthcare-lifesciences', 'Clinical healthcare, biotechnology, medical research, and pharmaceuticals', NULL, TRUE, 5)
ON CONFLICT (slug) DO UPDATE 
SET name = EXCLUDED.name, description = EXCLUDED.description, is_active = EXCLUDED.is_active, display_order = EXCLUDED.display_order;

-- Child Categories
INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Software Development', 'software-development', 'Frontend, backend, mobile, and full-stack software development', id, TRUE, 1
FROM job_categories WHERE slug = 'technology'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Cloud & DevOps', 'cloud-devops', 'Site reliability engineering, Kubernetes, CI/CD, and multi-cloud operations', id, TRUE, 2
FROM job_categories WHERE slug = 'technology'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Data Science & AI', 'data-ai', 'Machine learning, generative AI, data engineering, and business analytics', id, TRUE, 3
FROM job_categories WHERE slug = 'technology'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Product Management', 'product-management', 'Product strategy, technical product management, roadmap leadership', id, TRUE, 1
FROM job_categories WHERE slug = 'product-design'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'UI/UX Design', 'ui-ux-design', 'Design systems, user interface prototyping, usability research', id, TRUE, 2
FROM job_categories WHERE slug = 'product-design'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Sales & Business Development', 'sales-business-dev', 'Enterprise account executives, SDRs, and strategic partnerships', id, TRUE, 1
FROM job_categories WHERE slug = 'sales-marketing'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Finance & Accounting', 'finance-accounting', 'Corporate FP&A, accounting, auditing, and financial strategy', id, TRUE, 1
FROM job_categories WHERE slug = 'operations-finance'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Human Resources & Talent', 'human-resources', 'Talent acquisition, total rewards, people operations, HRBP', id, TRUE, 2
FROM job_categories WHERE slug = 'operations-finance'
ON CONFLICT (slug) DO NOTHING;

-- 7. Associate standard skills with category_id
UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'software-development')
WHERE LOWER(s.name) IN ('java', 'spring boot', 'javascript', 'typescript', 'c++', 'c#', '.net', 'react', 'angular', 'vue.js', 'next.js', 'go', 'rest apis', 'microservices')
  AND s.category_id IS NULL;

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'cloud-devops')
WHERE LOWER(s.name) IN ('aws', 'docker', 'kubernetes', 'linux', 'terraform', 'ci/cd', 'git')
  AND s.category_id IS NULL;

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'data-ai')
WHERE LOWER(s.name) IN ('python', 'data analysis', 'machine learning', 'sql', 'postgresql', 'mysql', 'redis', 'mongodb')
  AND s.category_id IS NULL;

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'ui-ux-design')
WHERE LOWER(s.name) IN ('figma', 'tailwind css')
  AND s.category_id IS NULL;

-- 8. Seed Standard Skill Aliases
INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'k8s', 'k8s' FROM skills s WHERE LOWER(s.name) = 'kubernetes'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'postgres', 'postgres' FROM skills s WHERE LOWER(s.name) = 'postgresql'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'pgsql', 'pgsql' FROM skills s WHERE LOWER(s.name) = 'postgresql'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'js', 'js' FROM skills s WHERE LOWER(s.name) = 'javascript'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'ts', 'ts' FROM skills s WHERE LOWER(s.name) = 'typescript'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'reactjs', 'reactjs' FROM skills s WHERE LOWER(s.name) = 'react'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'nodejs', 'nodejs' FROM skills s WHERE LOWER(s.name) = 'node.js'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'springboot', 'springboot' FROM skills s WHERE LOWER(s.name) = 'spring boot'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'py', 'py' FROM skills s WHERE LOWER(s.name) = 'python'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'golang', 'golang' FROM skills s WHERE LOWER(s.name) IN ('go', 'golang') LIMIT 1
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'amazon web services', 'amazon web services' FROM skills s WHERE LOWER(s.name) = 'aws'
ON CONFLICT (normalized_alias) DO NOTHING;

-- 9. Seed Standard Locations (Countries, States, Cities)
-- Countries
INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
VALUES 
    ('GLOBAL', 'REMOTE', 'Remote / Anywhere', 'remote / anywhere', 'REMOTE', NULL, TRUE, 0),
    ('COUNTRY', 'IN', 'India', 'india', 'IN', NULL, TRUE, 1),
    ('COUNTRY', 'US', 'United States', 'united states', 'US', NULL, TRUE, 2),
    ('COUNTRY', 'GB', 'United Kingdom', 'united kingdom', 'GB', NULL, TRUE, 3),
    ('COUNTRY', 'SG', 'Singapore', 'singapore', 'SG', NULL, TRUE, 4),
    ('COUNTRY', 'AE', 'United Arab Emirates', 'united arab emirates', 'AE', NULL, TRUE, 5)
ON CONFLICT DO NOTHING;

-- States in India
INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'KA', 'Karnataka', 'karnataka', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'MH', 'Maharashtra', 'maharashtra', 'IN', id, TRUE, 2
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'TS', 'Telangana', 'telangana', 'IN', id, TRUE, 3
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'DL', 'Delhi NCR', 'delhi ncr', 'IN', id, TRUE, 4
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'TN', 'Tamil Nadu', 'tamil nadu', 'IN', id, TRUE, 5
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

-- Cities in India
INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'BLR', 'Bengaluru', 'bengaluru', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'KA' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'BOM', 'Mumbai', 'mumbai', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'MH' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'PNQ', 'Pune', 'pune', 'IN', id, TRUE, 2
FROM location_references WHERE code = 'MH' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'HYD', 'Hyderabad', 'hyderabad', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'TS' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'DEL', 'New Delhi', 'new delhi', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'DL' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'MAA', 'Chennai', 'chennai', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'TN' AND type = 'STATE'
ON CONFLICT DO NOTHING;

-- States & Cities in US
INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'CA', 'California', 'california', 'US', id, TRUE, 1
FROM location_references WHERE code = 'US' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'NY', 'New York', 'new york', 'US', id, TRUE, 2
FROM location_references WHERE code = 'US' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'WA', 'Washington', 'washington', 'US', id, TRUE, 3
FROM location_references WHERE code = 'US' AND type = 'COUNTRY'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'SFO', 'San Francisco', 'san francisco', 'US', id, TRUE, 1
FROM location_references WHERE code = 'CA' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'NYC', 'New York City', 'new york city', 'US', id, TRUE, 1
FROM location_references WHERE code = 'NY' AND type = 'STATE'
ON CONFLICT DO NOTHING;

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'SEA', 'Seattle', 'seattle', 'US', id, TRUE, 1
FROM location_references WHERE code = 'WA' AND type = 'STATE'
ON CONFLICT DO NOTHING;

-- 10. Backfill existing job_postings category_id and location_id where possible
UPDATE job_postings j
SET category_id = c.id
FROM job_categories c
WHERE j.category_id IS NULL
  AND c.parent_id IS NULL
  AND LOWER(j.department) = LOWER(c.name);

UPDATE job_postings j
SET location_id = l.id
FROM location_references l
WHERE j.location_id IS NULL
  AND l.type = 'CITY'
  AND LOWER(j.location) LIKE '%' || LOWER(l.name) || '%';
