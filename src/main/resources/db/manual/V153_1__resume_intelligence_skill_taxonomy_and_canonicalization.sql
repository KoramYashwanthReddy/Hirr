-- ============================================================
-- V153_1: RESUME INTELLIGENCE MODULE 10: ENTERPRISE SKILL TAXONOMY, CANONICALIZATION & MATCHING
-- ============================================================

-- 1. Extend Canonical Skills Table
ALTER TABLE skills ADD COLUMN IF NOT EXISTS parent_skill_id BIGINT;
ALTER TABLE skills ADD COLUMN IF NOT EXISTS is_deprecated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE skills ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_skills_parent_skill_id ON skills (parent_skill_id);
CREATE INDEX IF NOT EXISTS idx_skills_is_deprecated ON skills (is_deprecated);

-- 2. Extend Skill Aliases Table
ALTER TABLE skill_aliases ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE;
CREATE INDEX IF NOT EXISTS idx_skill_aliases_active ON skill_aliases (is_active);

-- 3. Resume Skill Canonicalizations Table
CREATE TABLE IF NOT EXISTS resume_skill_canonicalizations (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    status_display VARCHAR(255),
    canonical_skills_count INT NOT NULL DEFAULT 0,
    ambiguous_skills_count INT NOT NULL DEFAULT 0,
    unrecognized_skills_count INT NOT NULL DEFAULT 0,
    canonicalized_skills_json TEXT,
    ambiguous_skills_json TEXT,
    unrecognized_skills_json TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_skills_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_skills_doc FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_skills_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_skills_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_skills_version ON resume_skill_canonicalizations (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_skills_doc ON resume_skill_canonicalizations (document_id);
CREATE INDEX IF NOT EXISTS idx_resume_skills_candidate ON resume_skill_canonicalizations (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_skills_status ON resume_skill_canonicalizations (status);

-- 4. Taxonomy Review Items Table (Ambiguous & Unrecognized Terms)
CREATE TABLE IF NOT EXISTS skill_review_items (
    id BIGSERIAL PRIMARY KEY,
    term VARCHAR(150) NOT NULL,
    normalized_term VARCHAR(150) NOT NULL,
    source_type VARCHAR(50) NOT NULL DEFAULT 'RESUME_EXTRACTION',
    document_id BIGINT,
    candidate_id BIGINT,
    review_type VARCHAR(50) NOT NULL,
    suggested_skill_ids VARCHAR(255),
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    resolved_skill_id BIGINT,
    resolved_by VARCHAR(100),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skill_review_status ON skill_review_items (status);
CREATE INDEX IF NOT EXISTS idx_skill_review_norm_term ON skill_review_items (normalized_term);
CREATE INDEX IF NOT EXISTS idx_skill_review_candidate ON skill_review_items (candidate_id);
CREATE INDEX IF NOT EXISTS idx_skill_review_doc ON skill_review_items (document_id);

-- 5. Seed Core Skill Aliases
INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Core Java', 'core java', TRUE FROM skills s WHERE LOWER(s.name) = 'java'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Java 21', 'java 21', TRUE FROM skills s WHERE LOWER(s.name) = 'java'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Python 3', 'python 3', TRUE FROM skills s WHERE LOWER(s.name) = 'python'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'JS', 'js', TRUE FROM skills s WHERE LOWER(s.name) = 'javascript'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'TS', 'ts', TRUE FROM skills s WHERE LOWER(s.name) = 'typescript'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Golang', 'golang', TRUE FROM skills s WHERE LOWER(s.name) IN ('go', 'golang') LIMIT 1
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'React.js', 'react.js', TRUE FROM skills s WHERE LOWER(s.name) = 'react'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'ReactJS', 'reactjs', TRUE FROM skills s WHERE LOWER(s.name) = 'react'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'SpringBoot', 'springboot', TRUE FROM skills s WHERE LOWER(s.name) = 'spring boot'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Postgres', 'postgres', TRUE FROM skills s WHERE LOWER(s.name) = 'postgresql'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'K8s', 'k8s', TRUE FROM skills s WHERE LOWER(s.name) = 'kubernetes'
ON CONFLICT (normalized_alias) DO NOTHING;

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Amazon Web Services', 'amazon web services', TRUE FROM skills s WHERE LOWER(s.name) = 'aws'
ON CONFLICT (normalized_alias) DO NOTHING;

