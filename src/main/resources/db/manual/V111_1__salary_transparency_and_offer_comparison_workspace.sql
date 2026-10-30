-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V111.1
-- DOMAIN: RECRUITMENT_COMPENSATION_TRANSPARENCY
-- DESCRIPTION: Module 47 - Salary Transparency & Offer Comparison Workspace
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

-- 1. Create table for Candidate Saved Comparisons
CREATE TABLE IF NOT EXISTS candidate_saved_comparisons (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    notes VARCHAR(2000),
    items_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Performance Indexes for Candidate Isolation and Lookups
CREATE INDEX IF NOT EXISTS idx_cand_saved_comp_candidate_id 
    ON candidate_saved_comparisons(candidate_id);

CREATE INDEX IF NOT EXISTS idx_cand_saved_comp_cand_created 
    ON candidate_saved_comparisons(candidate_id, created_at DESC);

-- 3. Comments for Schema Documentation & Auditing
COMMENT ON TABLE candidate_saved_comparisons IS 'Persistent candidate offer and advertised compensation comparison workspaces';
COMMENT ON COLUMN candidate_saved_comparisons.candidate_id IS 'Candidate user ID who owns this comparison workspace';
COMMENT ON COLUMN candidate_saved_comparisons.items_json IS 'JSON array of canonical references ({sourceType: JOB|OFFER, sourceId: number})';

